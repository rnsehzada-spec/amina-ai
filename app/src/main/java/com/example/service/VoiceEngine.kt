package com.example.service

import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import android.speech.tts.UtteranceProgressListener
import android.speech.tts.Voice
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.util.Locale
import java.util.UUID

data class VoiceOption(
    val id: String,
    val displayName: String,
    val localeTag: String
)

enum class VoiceEngineState {
    IDLE,
    LISTENING,
    SPEAKING,
    PAUSED,
    ERROR
}

class VoiceEngine(private val context: Context) {

    private var speechRecognizer: SpeechRecognizer? = null
    private var textToSpeech: TextToSpeech? = null
    private var ttsReady = false
    private var lastSpokenText: String = ""
    private var activeVoiceName: String = ""
    private var activeRate: Float = 1.0f
    private var activePitch: Float = 1.0f
    private var activeLocaleTag: String = "en-IN"
    private var onFinalTranscript: ((String) -> Unit)? = null
    private var onSpeechComplete: (() -> Unit)? = null

    private val _state = MutableStateFlow(VoiceEngineState.IDLE)
    val state: StateFlow<VoiceEngineState> = _state.asStateFlow()

    private val _partialTranscript = MutableStateFlow("")
    val partialTranscript: StateFlow<String> = _partialTranscript.asStateFlow()

    private val _amplitude = MutableStateFlow(0f)
    val amplitude: StateFlow<Float> = _amplitude.asStateFlow()

    private val _errorMessage = MutableStateFlow<String?>(null)
    val errorMessage: StateFlow<String?> = _errorMessage.asStateFlow()

    private val _availableVoices = MutableStateFlow<List<VoiceOption>>(emptyList())
    val availableVoices: StateFlow<List<VoiceOption>> = _availableVoices.asStateFlow()

    val isRecognitionAvailable: Boolean
        get() = SpeechRecognizer.isRecognitionAvailable(context)

    init {
        initTts()
    }

    private fun initTts() {
        textToSpeech = TextToSpeech(context.applicationContext) { status ->
            if (status == TextToSpeech.SUCCESS) {
                ttsReady = true
                textToSpeech?.setOnUtteranceProgressListener(object : UtteranceProgressListener() {
                    override fun onStart(utteranceId: String?) {
                        _state.value = VoiceEngineState.SPEAKING
                        _amplitude.value = 0.6f
                    }

                    override fun onDone(utteranceId: String?) {
                        _amplitude.value = 0f
                        if (_state.value == VoiceEngineState.SPEAKING) {
                            _state.value = VoiceEngineState.IDLE
                            onSpeechComplete?.invoke()
                        }
                    }

                    @Deprecated("Deprecated in Java")
                    override fun onError(utteranceId: String?) {
                        _amplitude.value = 0f
                        _state.value = VoiceEngineState.ERROR
                    }
                })
                refreshVoices()
                applyVoiceSettings(activeVoiceName, activeRate, activePitch, activeLocaleTag)
            }
        }
    }

    private fun refreshVoices() {
        val tts = textToSpeech ?: return
        val voices = try {
            tts.voices.orEmpty()
                .filter { v ->
                    val lang = v.locale.language.lowercase()
                    lang == "en" || lang == "hi"
                }
                .sortedWith(compareBy({ it.locale.language }, { it.locale.country }, { it.name }))
                .take(24)
                .map { v: Voice ->
                    val label = "${v.locale.displayLanguage} (${v.locale.country.ifBlank { "Global" }}) • ${v.name.takeLast(10)}"
                    VoiceOption(id = v.name, displayName = label, localeTag = v.locale.toLanguageTag())
                }
        } catch (_: Exception) {
            emptyList()
        }
        _availableVoices.value = voices
    }

    fun applyVoiceSettings(voiceName: String, rate: Float, pitch: Float, localeTag: String) {
        activeVoiceName = voiceName
        activeRate = rate.coerceIn(0.5f, 2.0f)
        activePitch = pitch.coerceIn(0.5f, 2.0f)
        activeLocaleTag = localeTag.ifBlank { "en-IN" }

        val tts = textToSpeech ?: return
        if (!ttsReady) return

        tts.setSpeechRate(activeRate)
        tts.setPitch(activePitch)

        if (voiceName.isNotBlank()) {
            val match = tts.voices?.firstOrNull { it.name == voiceName }
            if (match != null) {
                tts.voice = match
                return
            }
        }
        val locale = Locale.forLanguageTag(activeLocaleTag)
        tts.language = locale
    }

    fun startListening(
        localeTag: String = activeLocaleTag,
        onResult: (String) -> Unit
    ) {
        if (!isRecognitionAvailable) {
            _errorMessage.value = "Speech recognition service is unavailable on this device."
            _state.value = VoiceEngineState.ERROR
            return
        }
        stopSpeaking()
        _errorMessage.value = null
        _partialTranscript.value = ""
        onFinalTranscript = onResult

        val recognizer = speechRecognizer ?: SpeechRecognizer.createSpeechRecognizer(context).also {
            speechRecognizer = it
            it.setRecognitionListener(createRecognitionListener())
        }

        val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
            putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
            putExtra(RecognizerIntent.EXTRA_LANGUAGE, localeTag)
            putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
            putExtra(RecognizerIntent.EXTRA_MAX_RESULTS, 1)
        }
        try {
            _state.value = VoiceEngineState.LISTENING
            recognizer.startListening(intent)
        } catch (e: Exception) {
            _errorMessage.value = e.localizedMessage ?: "Could not start microphone."
            _state.value = VoiceEngineState.ERROR
        }
    }

    fun stopListening() {
        try {
            speechRecognizer?.stopListening()
            speechRecognizer?.cancel()
        } catch (_: Exception) {
        }
        _amplitude.value = 0f
        if (_state.value == VoiceEngineState.LISTENING) {
            _state.value = VoiceEngineState.IDLE
        }
    }

    fun speak(
        text: String,
        onDone: (() -> Unit)? = null
    ) {
        val cleaned = cleanMarkdownForSpeech(text)
        if (cleaned.isBlank()) return
        stopListening()
        lastSpokenText = cleaned
        onSpeechComplete = onDone
        _errorMessage.value = null

        val tts = textToSpeech
        if (!ttsReady || tts == null) {
            _errorMessage.value = "Text-to-speech engine is still initializing."
            return
        }
        applyVoiceSettings(activeVoiceName, activeRate, activePitch, activeLocaleTag)
        _state.value = VoiceEngineState.SPEAKING
        tts.speak(cleaned, TextToSpeech.QUEUE_FLUSH, null, UUID.randomUUID().toString())
    }

    fun pauseSpeaking() {
        if (_state.value == VoiceEngineState.SPEAKING) {
            textToSpeech?.stop()
            _amplitude.value = 0f
            _state.value = VoiceEngineState.PAUSED
        }
    }

    fun resumeSpeaking() {
        if (_state.value == VoiceEngineState.PAUSED && lastSpokenText.isNotBlank()) {
            speak(lastSpokenText, onSpeechComplete)
        }
    }

    fun stopSpeaking() {
        onSpeechComplete = null
        textToSpeech?.stop()
        _amplitude.value = 0f
        if (_state.value == VoiceEngineState.SPEAKING || _state.value == VoiceEngineState.PAUSED) {
            _state.value = VoiceEngineState.IDLE
        }
    }

    fun stopAll() {
        stopListening()
        stopSpeaking()
        _partialTranscript.value = ""
        _errorMessage.value = null
        _state.value = VoiceEngineState.IDLE
    }

    fun clearError() {
        _errorMessage.value = null
        if (_state.value == VoiceEngineState.ERROR) {
            _state.value = VoiceEngineState.IDLE
        }
    }

    fun release() {
        try {
            speechRecognizer?.destroy()
            speechRecognizer = null
            textToSpeech?.stop()
            textToSpeech?.shutdown()
            textToSpeech = null
        } catch (_: Exception) {
        }
    }

    private fun createRecognitionListener() = object : RecognitionListener {
        override fun onReadyForSpeech(params: Bundle?) {
            _state.value = VoiceEngineState.LISTENING
        }

        override fun onBeginningOfSpeech() {}

        override fun onRmsChanged(rmsdB: Float) {
            val normalized = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
            _amplitude.value = normalized
        }

        override fun onBufferReceived(buffer: ByteArray?) {}

        override fun onEndOfSpeech() {
            _amplitude.value = 0.1f
        }

        override fun onError(error: Int) {
            _amplitude.value = 0f
            val msg = when (error) {
                SpeechRecognizer.ERROR_AUDIO -> "Microphone audio error."
                SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network needed for speech recognition."
                SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again."
                SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "No speech detected."
                SpeechRecognizer.ERROR_RECOGNIZER_BUSY -> "Speech engine busy. Try again."
                else -> "Speech recognition unavailable (code $error)."
            }
            _errorMessage.value = msg
            _state.value = VoiceEngineState.ERROR
        }

        override fun onResults(results: Bundle?) {
            _amplitude.value = 0f
            val text = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                ?.trim()
                .orEmpty()
            _partialTranscript.value = text
            _state.value = VoiceEngineState.IDLE
            if (text.isNotBlank()) {
                onFinalTranscript?.invoke(text)
            }
        }

        override fun onPartialResults(partialResults: Bundle?) {
            val text = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)
                ?.firstOrNull()
                .orEmpty()
            if (text.isNotBlank()) {
                _partialTranscript.value = text
            }
        }

        override fun onEvent(eventType: Int, params: Bundle?) {}
    }

    private fun cleanMarkdownForSpeech(raw: String): String {
        return raw
            .replace(Regex("```[\\s\\S]*?```"), " Code block omitted. ")
            .replace(Regex("`([^`]*)`"), "$1")
            .replace(Regex("\\*\\*([^*]*)\\*\\*"), "$1")
            .replace(Regex("\\*([^*]*)\\*"), "$1")
            .replace(Regex("#+\\s*"), "")
            .replace(Regex("\\[([^]]+)]\\([^)]+\\)"), "$1")
            .replace(Regex("https?://\\S+"), "")
            .replace(Regex("\\s+"), " ")
            .trim()
    }
}
