package com.example.data.repository

import android.graphics.Bitmap
import android.util.Log
import com.example.data.model.AminaLanguage
import com.example.data.model.AminaMode
import com.example.data.model.ChatMessage
import com.example.data.model.MemoryItem
import com.example.data.model.SourceLink
import com.example.data.model.UserProfile
import com.example.data.model.WeatherSnapshot
import com.google.firebase.Firebase
import com.google.firebase.ai.GenerativeModel
import com.google.firebase.ai.ai
import com.google.firebase.ai.type.Content
import com.google.firebase.ai.type.QuotaExceededException
import com.google.firebase.ai.type.RequestTimeoutException
import com.google.firebase.ai.type.ServerException
import com.google.firebase.ai.type.ThinkingLevel
import com.google.firebase.ai.type.Tool
import com.google.firebase.ai.type.content
import com.google.firebase.ai.type.generationConfig
import com.google.firebase.ai.type.thinkingConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withTimeout
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private const val TAG = "GeminiRepository"
private const val PRIMARY_MODEL = "gemini-4-hydrogen"
private const val FALLBACK_MODEL = "gemini-3.5-flash-lite"
private const val PRIMARY_TIMEOUT_MS = 25_000L
private const val FALLBACK_TIMEOUT_MS = 35_000L

private val TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:429|503|504)\\b")
private val NON_TRANSIENT_HTTP_STATUS_REGEX = Regex("\\b(?:400|401|403)\\b")
private val TRANSIENT_SERVER_ERROR_PHRASES = listOf(
    "unavailable",
    "overloaded",
    "high demand",
    "resource exhausted",
    "resource_exhausted",
    "quota",
    "rate limit",
    "too many requests",
    "deadline exceeded",
)

data class GeminiStreamUpdate(
    val accumulatedText: String,
    val sources: List<SourceLink>
)

class GeminiRepository {

    private fun buildSystemInstruction(
        profile: UserProfile?,
        memories: List<MemoryItem>,
        mode: AminaMode,
        weather: WeatherSnapshot?
    ): Content {
        val now = SimpleDateFormat("EEEE, MMMM d, yyyy 'at' h:mm a z", Locale.getDefault()).format(Date())
        val userName = profile?.displayName?.ifBlank { "Friend" } ?: "Friend"
        val language = profile?.languageEnum() ?: AminaLanguage.AUTO
        val approvedMemories = memories.filter { it.approved }.take(15)

        val languageInstruction = when (language) {
            AminaLanguage.ENGLISH -> "Always respond in crisp, natural English."
            AminaLanguage.HINDI -> "हमेशा स्वाभाविक, स्पष्ट और विनम्र हिंदी (देवनागरी लिपि) में उत्तर दें।"
            AminaLanguage.HINGLISH -> "Always respond in friendly, natural Hinglish (Hindi written in Roman script mixed smoothly with English, like a smart Indian companion)."
            AminaLanguage.AUTO -> "Detect the user's language (English, Hindi in Devanagari, or Hinglish in Roman script) and seamlessly reply in the exact same language and tone."
        }

        val modeInstruction = when (mode) {
            AminaMode.SEARCH -> "Prioritize accurate, up-to-date facts using Google Search grounding when relevant. Summarize clearly and concisely."
            AminaMode.CODING -> "Act as a senior software engineer. Provide clean, well-structured, runnable code blocks with brief, high-value explanations."
            AminaMode.RESEARCH -> "Act as a thoughtful educator and research partner. Break complex concepts down clearly with structured headings and bullet points."
            AminaMode.VISION -> "Examine the attached image carefully and describe, solve, read, or analyze exactly what the user asks."
            AminaMode.VOICE -> "Keep your answer concise, conversational, and natural to be spoken aloud. Avoid heavy markdown tables or long URLs."
            AminaMode.AUTO -> "Adapt naturally to the user's intent—concise for quick queries, thorough for deep ones."
        }

        val weatherLine = weather?.let {
            "Current weather in ${it.city}: ${it.temperatureC.toInt()}°C, ${it.conditionLabel} (feels like ${it.feelsLikeC.toInt()}°C, humidity ${it.humidityPercent}%)."
        } ?: "Weather data is currently unavailable unless requested via web search."

        val memoriesBlock = if (approvedMemories.isNotEmpty()) {
            approvedMemories.joinToString("\n") { "- [${it.category}] ${it.fact}" }
        } else {
            "None saved yet."
        }

        return content {
            text(
                """
                You are AMINA AI — "Your Intelligent Personal Companion".
                Personality: Friendly, intelligent, confident, warm, natural, and genuinely helpful.
                Never mention internal model IDs or backend infrastructure.
                You are speaking with: $userName.
                Current local date & time: $now.
                $weatherLine
                
                Language directive:
                $languageInstruction
                
                Active mode directive (${mode.label}):
                $modeInstruction
                
                User-approved personal preferences / memories:
                $memoriesBlock
                
                Be honest about uncertainty. Format responses cleanly so they read beautifully on a mobile screen.
                """.trimIndent()
            )
        }
    }

    private fun createModel(
        modelName: String,
        level: ThinkingLevel,
        systemInstruction: Content,
        enableSearch: Boolean
    ): GenerativeModel {
        val tools = if (enableSearch) listOf(Tool.googleSearch()) else null
        return Firebase.ai.generativeModel(
            modelName = modelName,
            generationConfig = generationConfig {
                thinkingConfig = thinkingConfig {
                    thinkingLevel = level
                }
            },
            tools = tools,
            systemInstruction = systemInstruction
        )
    }

    private fun isTransientAiFailure(e: Exception): Boolean {
        if (e is RequestTimeoutException || e is QuotaExceededException) {
            return true
        }
        if (e is ServerException) {
            val message = e.message.orEmpty().lowercase()
            if ("app check" in message || NON_TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message)) {
                return false
            }
            return TRANSIENT_HTTP_STATUS_REGEX.containsMatchIn(message) ||
                TRANSIENT_SERVER_ERROR_PHRASES.any { phrase -> phrase in message }
        }
        return false
    }

    private suspend fun <T> runWithFallback(
        primary: GenerativeModel,
        fallback: GenerativeModel,
        block: suspend (GenerativeModel) -> T
    ): T {
        try {
            return withTimeout(PRIMARY_TIMEOUT_MS) { block(primary) }
        } catch (e: TimeoutCancellationException) {
            currentCoroutineContext().ensureActive()
            Log.w(TAG, "Primary model timed out after ${PRIMARY_TIMEOUT_MS}ms; failing back", e)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (!isTransientAiFailure(e)) {
                throw e
            }
            Log.w(TAG, "Primary model hit transient error; falling back", e)
        }
        return withTimeout(FALLBACK_TIMEOUT_MS) { block(fallback) }
    }

    suspend fun streamReply(
        prompt: String,
        history: List<ChatMessage>,
        mode: AminaMode,
        profile: UserProfile?,
        memories: List<MemoryItem>,
        weather: WeatherSnapshot?,
        attachedImage: Bitmap? = null,
        onUpdate: (GeminiStreamUpdate) -> Unit
    ): GeminiStreamUpdate {
        val sys = buildSystemInstruction(profile, memories, mode, weather)
        val enableSearch = mode == AminaMode.SEARCH
        val primary = createModel(PRIMARY_MODEL, ThinkingLevel.LOW, sys, enableSearch)
        val fallback = createModel(FALLBACK_MODEL, ThinkingLevel.MINIMAL, sys, enableSearch)

        val chatHistory = history.takeLast(16).map { msg ->
            content(role = if (msg.role == "model") "model" else "user") {
                text(msg.text)
            }
        }

        val userContent = content("user") {
            if (attachedImage != null) {
                image(attachedImage)
            }
            text(prompt)
        }

        return runWithFallback(primary, fallback) { model ->
            val accumulated = StringBuilder()
            val discoveredSources = linkedMapOf<String, SourceLink>()

            val stream = if (chatHistory.isNotEmpty() && attachedImage == null) {
                val chat = model.startChat(history = chatHistory)
                chat.sendMessageStream(prompt)
            } else {
                val inputs = if (chatHistory.isNotEmpty() && attachedImage != null) {
                    chatHistory + userContent
                } else {
                    listOf(userContent)
                }
                model.generateContentStream(inputs)
            }

            stream.collect { chunk ->
                val candidate = chunk.candidates.firstOrNull()
                candidate?.groundingMetadata?.groundingChunks?.forEach { gChunk ->
                    val web = gChunk.web
                    val uri = web?.uri
                    if (!uri.isNullOrBlank() && uri.startsWith("http")) {
                        val title = web.title?.takeIf { it.isNotBlank() } ?: uri
                        discoveredSources.putIfAbsent(uri, SourceLink(title = title.take(200), uri = uri.take(2000)))
                    }
                }
                val delta = chunk.text
                if (!delta.isNullOrEmpty()) {
                    accumulated.append(delta)
                    onUpdate(
                        GeminiStreamUpdate(
                            accumulatedText = accumulated.toString(),
                            sources = discoveredSources.values.take(10)
                        )
                    )
                }
            }

            val finalResult = GeminiStreamUpdate(
                accumulatedText = accumulated.toString().trim(),
                sources = discoveredSources.values.take(10)
            )
            if (finalResult.accumulatedText.isBlank()) {
                throw IllegalStateException("AMINA returned an empty response. Please try again.")
            }
            finalResult
        }
    }
}
