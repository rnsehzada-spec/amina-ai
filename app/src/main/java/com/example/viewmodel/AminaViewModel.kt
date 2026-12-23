package com.example.viewmodel

import android.content.Context
import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.LocalPreferences
import com.example.data.model.AminaLanguage
import com.example.data.model.AminaMode
import com.example.data.model.AsyncState
import com.example.data.model.ChatMessage
import com.example.data.model.Conversation
import com.example.data.model.MemoryItem
import com.example.data.model.ReminderItem
import com.example.data.model.SavedNote
import com.example.data.model.SourceLink
import com.example.data.model.TaskItem
import com.example.data.model.TaskPriority
import com.example.data.model.ThemeMode
import com.example.data.model.UserProfile
import com.example.data.model.WeatherSnapshot
import com.example.data.repository.FirestoreRepository
import com.example.data.repository.GeminiRepository
import com.example.data.repository.WeatherRepository
import com.example.service.ReminderScheduler
import com.example.service.VoiceEngine
import com.example.service.VoiceEngineState
import com.example.service.VoiceOption
import com.example.service.WakeWordService
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "AminaViewModel"

data class VoiceTurn(
    val id: String,
    val isUser: Boolean,
    val text: String,
    val sources: List<SourceLink> = emptyList()
)

data class ChatComposerState(
    val mode: AminaMode = AminaMode.AUTO,
    val isGenerating: Boolean = false,
    val streamingText: String = "",
    val streamingSources: List<SourceLink> = emptyList(),
    val errorMessage: String? = null,
    val lastFailedPrompt: String? = null,
    val pendingImage: Bitmap? = null
)

@OptIn(ExperimentalCoroutinesApi::class)
class AminaViewModel(
    private val appContext: Context,
    private val firestoreRepo: FirestoreRepository,
    private val geminiRepo: GeminiRepository,
    private val weatherRepo: WeatherRepository,
    private val localPrefs: LocalPreferences,
    private val displayNameFallback: String
) : ViewModel() {

    val voiceEngine = VoiceEngine(appContext)

    private fun <T> Flow<T>.toAsyncState(errorFallback: String): StateFlow<AsyncState<T>> =
        map<T, AsyncState<T>> { AsyncState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                emit(AsyncState.Error(rootError.message ?: errorFallback))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = AsyncState.Loading
            )

    val profileState: StateFlow<AsyncState<UserProfile?>> =
        firestoreRepo.observeUserProfile().toAsyncState("Unable to load profile")

    val conversationsState: StateFlow<AsyncState<List<Conversation>>> =
        firestoreRepo.observeConversations().toAsyncState("Unable to load chats")

    val tasksState: StateFlow<AsyncState<List<TaskItem>>> =
        firestoreRepo.observeTasks().toAsyncState("Unable to load tasks")

    val remindersState: StateFlow<AsyncState<List<ReminderItem>>> =
        firestoreRepo.observeReminders().toAsyncState("Unable to load reminders")

    val memoriesState: StateFlow<AsyncState<List<MemoryItem>>> =
        firestoreRepo.observeMemories().toAsyncState("Unable to load memories")

    val savedNotesState: StateFlow<AsyncState<List<SavedNote>>> =
        firestoreRepo.observeSavedNotes().toAsyncState("Unable to load saved notes")

    private val _activeConversationId = MutableStateFlow<String?>(null)
    val activeConversationId: StateFlow<String?> = _activeConversationId.asStateFlow()

    val messagesState: StateFlow<AsyncState<List<ChatMessage>>> =
        _activeConversationId
            .flatMapLatest { convId ->
                if (convId.isNullOrBlank()) {
                    flowOf(AsyncState.Success(emptyList()))
                } else {
                    firestoreRepo.observeMessages(convId)
                        .map<List<ChatMessage>, AsyncState<List<ChatMessage>>> { AsyncState.Success(it) }
                        .catch { error ->
                            val firestoreError = generateSequence(error) { it.cause }
                                .filterIsInstance<FirebaseFirestoreException>()
                                .firstOrNull()
                            if (firestoreError == null && error is CancellationException) throw error
                            emit(AsyncState.Error((firestoreError ?: error).message ?: "Failed to load messages"))
                        }
                }
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(5000L),
                initialValue = AsyncState.Success(emptyList())
            )

    private val _chatState = MutableStateFlow(ChatComposerState())
    val chatState: StateFlow<ChatComposerState> = _chatState.asStateFlow()

    private val _weatherState = MutableStateFlow<AsyncState<WeatherSnapshot>>(AsyncState.Loading)
    val weatherState: StateFlow<AsyncState<WeatherSnapshot>> = _weatherState.asStateFlow()

    private val _voiceTurns = MutableStateFlow<List<VoiceTurn>>(emptyList())
    val voiceTurns: StateFlow<List<VoiceTurn>> = _voiceTurns.asStateFlow()

    private val _voiceThinking = MutableStateFlow(false)
    val voiceThinking: StateFlow<Boolean> = _voiceThinking.asStateFlow()

    private val _voiceError = MutableStateFlow<String?>(null)
    val voiceError: StateFlow<String?> = _voiceError.asStateFlow()

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    val voiceEngineState: StateFlow<VoiceEngineState> = voiceEngine.state
    val voiceAmplitude: StateFlow<Float> = voiceEngine.amplitude
    val partialTranscript: StateFlow<String> = voiceEngine.partialTranscript
    val availableVoices: StateFlow<List<VoiceOption>> = voiceEngine.availableVoices

    private var activeGenerationJob: Job? = null
    private var voiceGenerationJob: Job? = null
    private var lastLoadedWeatherCity: String? = null

    init {
        viewModelScope.launch {
            firestoreRepo.ensureUserProfile(displayNameFallback)
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Profile sync failed" }
        }
        viewModelScope.launch {
            profileState.collect { state ->
                if (state is AsyncState.Success) {
                    val profile = state.data ?: return@collect
                    localPrefs.setThemeMode(profile.themeMode)
                    localPrefs.setWakeWordEnabled(profile.wakeWordEnabled)
                    localPrefs.setLastWeatherCity(profile.weatherCity)
                    localPrefs.setPreferredLanguage(profile.language)
                    voiceEngine.applyVoiceSettings(
                        voiceName = profile.voiceName,
                        rate = profile.speechRate.toFloat(),
                        pitch = profile.speechPitch.toFloat(),
                        localeTag = profile.languageEnum().speechTag
                    )
                    if (lastLoadedWeatherCity != profile.weatherCity && profile.weatherCity.isNotBlank()) {
                        lastLoadedWeatherCity = profile.weatherCity
                        refreshWeather(profile.weatherCity)
                    }
                }
            }
        }
    }

    private fun currentProfile(): UserProfile? =
        (profileState.value as? AsyncState.Success)?.data

    private fun currentMemories(): List<MemoryItem> =
        (memoriesState.value as? AsyncState.Success)?.data.orEmpty()

    private fun currentWeather(): WeatherSnapshot? =
        (weatherState.value as? AsyncState.Success)?.data

    private fun currentMessages(): List<ChatMessage> =
        (messagesState.value as? AsyncState.Success)?.data.orEmpty()

    fun clearStatusBanner() {
        _statusBanner.value = null
    }

    // region Weather
    fun refreshWeather(city: String? = null) {
        val targetCity = city?.trim()?.takeIf { it.isNotEmpty() }
            ?: currentProfile()?.weatherCity?.takeIf { it.isNotBlank() }
            ?: "New Delhi"
        viewModelScope.launch {
            _weatherState.value = AsyncState.Loading
            weatherRepo.fetchWeatherForCity(targetCity)
                .onSuccess { snapshot ->
                    lastLoadedWeatherCity = snapshot.city
                    _weatherState.value = AsyncState.Success(snapshot)
                }
                .onFailure { err ->
                    _weatherState.value = AsyncState.Error(err.localizedMessage ?: "Weather unavailable")
                }
        }
    }

    fun refreshWeatherByCoords(lat: Double, lon: Double) {
        viewModelScope.launch {
            _weatherState.value = AsyncState.Loading
            weatherRepo.fetchByCoords(lat, lon, "Current Location")
                .onSuccess { snapshot -> _weatherState.value = AsyncState.Success(snapshot) }
                .onFailure { err -> _weatherState.value = AsyncState.Error(err.localizedMessage ?: "Weather unavailable") }
        }
    }
    // endregion

    // region Chat
    fun setMode(mode: AminaMode) {
        _chatState.value = _chatState.value.copy(mode = mode)
    }

    fun attachImage(bitmap: Bitmap?) {
        _chatState.value = _chatState.value.copy(
            pendingImage = bitmap,
            mode = if (bitmap != null && _chatState.value.mode == AminaMode.AUTO) AminaMode.VISION else _chatState.value.mode
        )
    }

    fun startNewChat(mode: AminaMode = AminaMode.AUTO) {
        activeGenerationJob?.cancel()
        _activeConversationId.value = null
        _chatState.value = ChatComposerState(mode = mode)
    }

    fun openConversation(conversationId: String) {
        activeGenerationJob?.cancel()
        _activeConversationId.value = conversationId
        _chatState.value = _chatState.value.copy(
            isGenerating = false,
            streamingText = "",
            streamingSources = emptyList(),
            errorMessage = null,
            lastFailedPrompt = null
        )
    }

    fun sendChatMessage(rawPrompt: String, overrideMode: AminaMode? = null) {
        val image = _chatState.value.pendingImage
        val prompt = rawPrompt.trim().ifBlank {
            if (image != null) "Analyze this image and explain what you see." else return
        }
        val activeMode = overrideMode ?: if (image != null) AminaMode.VISION else _chatState.value.mode

        activeGenerationJob?.cancel()
        activeGenerationJob = viewModelScope.launch {
            _chatState.value = _chatState.value.copy(
                mode = activeMode,
                isGenerating = true,
                streamingText = "",
                streamingSources = emptyList(),
                errorMessage = null,
                lastFailedPrompt = null,
                pendingImage = null
            )

            val historySnapshot = currentMessages()
            var convId = _activeConversationId.value
            if (convId.isNullOrBlank()) {
                val createdId = firestoreRepo.createConversation(
                    title = prompt.take(48),
                    mode = activeMode,
                    preview = prompt.take(120)
                ).getOrElse { err ->
                    _chatState.value = _chatState.value.copy(
                        isGenerating = false,
                        errorMessage = err.localizedMessage ?: "Failed to save conversation.",
                        lastFailedPrompt = prompt
                    )
                    return@launch
                }
                convId = createdId
                _activeConversationId.value = createdId
            }

            firestoreRepo.appendMessage(
                conversationId = convId,
                role = "user",
                text = prompt,
                mode = activeMode,
                hasImage = image != null
            )

            try {
                val result = geminiRepo.streamReply(
                    prompt = prompt,
                    history = historySnapshot,
                    mode = activeMode,
                    profile = currentProfile(),
                    memories = currentMemories(),
                    weather = currentWeather(),
                    attachedImage = image
                ) { update ->
                    _chatState.value = _chatState.value.copy(
                        streamingText = update.accumulatedText,
                        streamingSources = update.sources
                    )
                }

                firestoreRepo.appendMessage(
                    conversationId = convId,
                    role = "model",
                    text = result.accumulatedText,
                    mode = activeMode,
                    sources = result.sources,
                    hasImage = false
                )

                _chatState.value = _chatState.value.copy(
                    isGenerating = false,
                    streamingText = "",
                    streamingSources = emptyList(),
                    errorMessage = null
                )

                if (currentProfile()?.autoSpeak == true) {
                    voiceEngine.speak(result.accumulatedText)
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Chat timed out", e)
                _chatState.value = _chatState.value.copy(
                    isGenerating = false,
                    streamingText = "",
                    errorMessage = "AMINA took too long to respond. Please check your connection and retry.",
                    lastFailedPrompt = prompt
                )
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Chat generation failed", e)
                _chatState.value = _chatState.value.copy(
                    isGenerating = false,
                    streamingText = "",
                    errorMessage = e.localizedMessage ?: "Unable to reach AMINA right now.",
                    lastFailedPrompt = prompt
                )
            }
        }
    }

    fun retryLastChat() {
        val prompt = _chatState.value.lastFailedPrompt ?: return
        sendChatMessage(prompt)
    }

    fun stopGenerating() {
        activeGenerationJob?.cancel()
        _chatState.value = _chatState.value.copy(
            isGenerating = false,
            streamingText = "",
            streamingSources = emptyList()
        )
    }

    fun deleteConversation(conversationId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteConversation(conversationId)
                .onSuccess {
                    if (_activeConversationId.value == conversationId) {
                        _activeConversationId.value = null
                    }
                    _statusBanner.value = "Chat deleted"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Delete failed" }
        }
    }

    fun toggleConversationPin(conversation: Conversation) {
        viewModelScope.launch {
            firestoreRepo.toggleConversationPinned(conversation.id, !conversation.pinned)
        }
    }
    // endregion

    // region Voice Assistant
    fun startVoiceListening() {
        _voiceError.value = null
        val localeTag = currentProfile()?.languageEnum()?.speechTag ?: "en-IN"
        voiceEngine.startListening(localeTag = localeTag) { transcript ->
            if (transcript.isNotBlank()) {
                handleVoiceTranscript(transcript)
            }
        }
    }

    fun stopVoiceAll() {
        voiceGenerationJob?.cancel()
        _voiceThinking.value = false
        voiceEngine.stopAll()
    }

    fun restartVoiceSession() {
        stopVoiceAll()
        _voiceTurns.value = emptyList()
        _voiceError.value = null
        startVoiceListening()
    }

    fun pauseOrResumeVoice() {
        when (voiceEngineState.value) {
            VoiceEngineState.SPEAKING -> voiceEngine.pauseSpeaking()
            VoiceEngineState.PAUSED -> voiceEngine.resumeSpeaking()
            VoiceEngineState.LISTENING -> voiceEngine.stopListening()
            else -> startVoiceListening()
        }
    }

    private fun handleVoiceTranscript(transcript: String) {
        val userTurn = VoiceTurn(
            id = "u_${System.currentTimeMillis()}",
            isUser = true,
            text = transcript
        )
        _voiceTurns.value = (_voiceTurns.value + userTurn).takeLast(16)
        _voiceThinking.value = true
        _voiceError.value = null

        val historyAsChat = _voiceTurns.value.dropLast(1).map { turn ->
            ChatMessage(role = if (turn.isUser) "user" else "model", text = turn.text, mode = AminaMode.VOICE.name)
        }

        voiceGenerationJob?.cancel()
        voiceGenerationJob = viewModelScope.launch {
            try {
                val reply = geminiRepo.streamReply(
                    prompt = transcript,
                    history = historyAsChat,
                    mode = AminaMode.VOICE,
                    profile = currentProfile(),
                    memories = currentMemories(),
                    weather = currentWeather()
                ) {}

                val modelTurn = VoiceTurn(
                    id = "m_${System.currentTimeMillis()}",
                    isUser = false,
                    text = reply.accumulatedText,
                    sources = reply.sources
                )
                _voiceTurns.value = (_voiceTurns.value + modelTurn).takeLast(16)
                _voiceThinking.value = false

                val continuous = currentProfile()?.continuousVoice == true
                voiceEngine.speak(reply.accumulatedText) {
                    if (continuous) {
                        viewModelScope.launch {
                            startVoiceListening()
                        }
                    }
                }
            } catch (e: TimeoutCancellationException) {
                _voiceThinking.value = false
                _voiceError.value = "Voice request timed out. Tap mic to try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _voiceThinking.value = false
                _voiceError.value = e.localizedMessage ?: "Voice response failed."
            }
        }
    }

    fun speakText(text: String) {
        voiceEngine.speak(text)
    }
    // endregion

    // region Tasks, Reminders, Memories & Saved Notes
    fun addTask(title: String, notes: String, priority: TaskPriority, category: String) {
        viewModelScope.launch {
            firestoreRepo.addTask(title, notes, priority, category)
                .onSuccess { _statusBanner.value = "Task added" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to add task" }
        }
    }

    fun toggleTask(task: TaskItem) {
        viewModelScope.launch {
            firestoreRepo.toggleTaskCompleted(task.id, !task.completed)
        }
    }

    fun deleteTask(taskId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteTask(taskId)
        }
    }

    fun addReminder(title: String, notes: String, triggerAtMs: Long) {
        viewModelScope.launch {
            val notifId = ((System.currentTimeMillis() % 1_000_000L) + 1000L)
            firestoreRepo.addReminder(title, notes, triggerAtMs, notifId)
                .onSuccess { id ->
                    ReminderScheduler.schedule(
                        appContext,
                        ReminderItem(
                            id = id,
                            title = title,
                            notes = notes,
                            triggerAtMs = triggerAtMs,
                            notificationId = notifId,
                            enabled = true
                        )
                    )
                    _statusBanner.value = "Reminder scheduled"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to schedule reminder" }
        }
    }

    fun toggleReminder(reminder: ReminderItem) {
        viewModelScope.launch {
            val next = !reminder.enabled
            firestoreRepo.toggleReminderEnabled(reminder.id, next)
                .onSuccess {
                    if (next) ReminderScheduler.schedule(appContext, reminder.copy(enabled = true))
                    else ReminderScheduler.cancel(appContext, reminder.notificationId.toInt())
                }
        }
    }

    fun deleteReminder(reminder: ReminderItem) {
        viewModelScope.launch {
            ReminderScheduler.cancel(appContext, reminder.notificationId.toInt())
            firestoreRepo.deleteReminder(reminder.id)
        }
    }

    fun addMemory(fact: String, category: String = "Preference") {
        viewModelScope.launch {
            firestoreRepo.addMemory(fact, category, approved = true)
                .onSuccess { _statusBanner.value = "Saved to AMINA memory" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save memory" }
        }
    }

    fun toggleMemory(memory: MemoryItem) {
        viewModelScope.launch {
            firestoreRepo.toggleMemoryApproved(memory.id, !memory.approved)
        }
    }

    fun deleteMemory(memoryId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteMemory(memoryId)
        }
    }

    fun saveMessageToLibrary(message: ChatMessage) {
        val title = message.text.lineSequence().firstOrNull { it.isNotBlank() }?.take(60) ?: "AMINA Insight"
        viewModelScope.launch {
            firestoreRepo.saveNote(
                title = title,
                content = message.text,
                tag = message.modeEnum().label,
                sources = message.sources
            ).onSuccess {
                _statusBanner.value = "Saved to Library"
            }.onFailure {
                _statusBanner.value = it.localizedMessage ?: "Failed to save note"
            }
        }
    }

    fun saveManualNote(title: String, content: String, tag: String) {
        viewModelScope.launch {
            firestoreRepo.saveNote(title, content, tag)
                .onSuccess { _statusBanner.value = "Note saved to Library" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save note" }
        }
    }

    fun deleteSavedNote(noteId: String) {
        viewModelScope.launch {
            firestoreRepo.deleteSavedNote(noteId)
        }
    }
    // endregion

    // region Settings & Personalization
    fun updateProfileField(updates: Map<String, Any?>, feedback: String? = null) {
        viewModelScope.launch {
            firestoreRepo.updateUserProfile(updates)
                .onSuccess { if (feedback != null) _statusBanner.value = feedback }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to save setting" }
        }
    }

    fun setThemeMode(mode: ThemeMode) {
        viewModelScope.launch { localPrefs.setThemeMode(mode.name) }
        updateProfileField(mapOf("themeMode" to mode.name))
    }

    fun setLanguage(lang: AminaLanguage) {
        viewModelScope.launch { localPrefs.setPreferredLanguage(lang.name) }
        updateProfileField(mapOf("language" to lang.name), "Language set to ${lang.label}")
    }

    fun setWakeWordEnabled(enabled: Boolean) {
        viewModelScope.launch { localPrefs.setWakeWordEnabled(enabled) }
        updateProfileField(mapOf("wakeWordEnabled" to enabled))
        if (enabled) WakeWordService.start(appContext)
        else WakeWordService.stop(appContext)
    }

    fun clearAllChats() {
        viewModelScope.launch {
            firestoreRepo.clearAllConversations()
                .onSuccess {
                    _activeConversationId.value = null
                    _statusBanner.value = "Chat history cleared"
                }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to clear history" }
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            firestoreRepo.clearAllMemories()
                .onSuccess { _statusBanner.value = "Memories cleared" }
                .onFailure { _statusBanner.value = it.localizedMessage ?: "Failed to clear memories" }
        }
    }
    // endregion

    override fun onCleared() {
        voiceEngine.release()
        super.onCleared()
    }
}
