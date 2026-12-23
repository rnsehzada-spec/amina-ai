package com.example.data.model

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

enum class AminaMode(val label: String, val hint: String) {
    AUTO("Auto", "Smart everyday companion"),
    SEARCH("Web Search", "Live answers with sources"),
    CODING("Coding", "Code, debug & architecture"),
    RESEARCH("Research", "Deep study & explanations"),
    VISION("Vision", "Analyze photos & screenshots"),
    VOICE("Voice", "Natural spoken replies")
}

enum class AminaLanguage(val label: String, val nativeLabel: String, val speechTag: String) {
    AUTO("Auto", "Auto-Detect", "en-IN"),
    ENGLISH("English", "English", "en-US"),
    HINDI("Hindi", "हिंदी", "hi-IN"),
    HINGLISH("Hinglish", "Hinglish", "en-IN")
}

enum class ThemeMode(val label: String) {
    DARK("Midnight Dark"),
    LIGHT("Frost Light"),
    SYSTEM("System")
}

enum class TaskPriority(val label: String) {
    LOW("Low"),
    MEDIUM("Medium"),
    HIGH("High")
}

@Keep
@IgnoreExtraProperties
data class SourceLink(
    val title: String = "",
    val uri: String = ""
)

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "Friend",
    val customGreeting: String = "",
    val language: String = AminaLanguage.AUTO.name,
    val themeMode: String = ThemeMode.DARK.name,
    val voiceName: String = "",
    val speechRate: Double = 1.0,
    val speechPitch: Double = 1.0,
    val autoSpeak: Boolean = false,
    val continuousVoice: Boolean = true,
    val wakeWordEnabled: Boolean = false,
    val weatherCity: String = "New Delhi",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun languageEnum(): AminaLanguage =
        enumValues<AminaLanguage>().firstOrNull { it.name == language } ?: AminaLanguage.AUTO

    fun themeEnum(): ThemeMode =
        enumValues<ThemeMode>().firstOrNull { it.name == themeMode } ?: ThemeMode.DARK
}

@Keep
@IgnoreExtraProperties
data class Conversation(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "New Conversation",
    val mode: String = AminaMode.AUTO.name,
    val lastMessagePreview: String = "",
    val messageCount: Long = 0L,
    val pinned: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun modeEnum(): AminaMode =
        enumValues<AminaMode>().firstOrNull { it.name == mode } ?: AminaMode.AUTO
}

@Keep
@IgnoreExtraProperties
data class ChatMessage(
    @DocumentId val id: String = "",
    val userId: String = "",
    val role: String = "user",
    val text: String = "",
    val mode: String = AminaMode.AUTO.name,
    val sources: List<SourceLink> = emptyList(),
    val hasImage: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    fun modeEnum(): AminaMode =
        enumValues<AminaMode>().firstOrNull { it.name == mode } ?: AminaMode.AUTO
}

@Keep
@IgnoreExtraProperties
data class TaskItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val priority: String = TaskPriority.MEDIUM.name,
    val category: String = "Personal",
    val completed: Boolean = false,
    val dueDateMs: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun priorityEnum(): TaskPriority =
        enumValues<TaskPriority>().firstOrNull { it.name == priority } ?: TaskPriority.MEDIUM
}

@Keep
@IgnoreExtraProperties
data class ReminderItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val notes: String = "",
    val triggerAtMs: Long = 0L,
    val notificationId: Long = 0L,
    val enabled: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MemoryItem(
    @DocumentId val id: String = "",
    val userId: String = "",
    val fact: String = "",
    val category: String = "Preference",
    val approved: Boolean = true,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class SavedNote(
    @DocumentId val id: String = "",
    val userId: String = "",
    val title: String = "",
    val content: String = "",
    val tag: String = "Insight",
    val sources: List<SourceLink> = emptyList(),
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

data class WeatherSnapshot(
    val city: String,
    val temperatureC: Double,
    val feelsLikeC: Double,
    val humidityPercent: Int,
    val windKmh: Double,
    val conditionLabel: String,
    val weatherCode: Int,
    val isDay: Boolean,
    val highC: Double,
    val lowC: Double,
    val updatedAtMs: Long
)

sealed interface AsyncState<out T> {
    data object Loading : AsyncState<Nothing>
    data class Success<T>(val data: T) : AsyncState<T>
    data class Error(val message: String) : AsyncState<Nothing>
}
