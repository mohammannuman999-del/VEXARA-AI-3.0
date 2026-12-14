package com.example.ui

import android.content.Context
import android.content.Intent
import androidx.core.content.ContextCompat
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.example.VexaraContainer
import com.example.agent.DeviceTelemetrySnapshot
import com.example.agent.PermissionStatusSnapshot
import com.example.agent.PhoneActionRequest
import com.example.config.GeminiModelOption
import com.example.config.ModelCatalog
import com.example.domain.OrchestratorTurnResult
import com.example.domain.model.ChatMessage
import com.example.domain.model.MemoryCategory
import com.example.domain.model.MemoryItem
import com.example.domain.model.SoulPersona
import com.example.domain.model.TaskPlan
import com.example.domain.model.VexaraSettings
import com.example.domain.model.VoiceLanguageMode
import com.example.domain.parser.ParsedMemorySuggestion
import com.example.media.ScreenShareState
import com.example.media.VexaraScreenShareService
import com.example.security.ApiKeyStatus
import com.example.voice.TtsAvailabilityStatus
import com.example.voice.VoiceState
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch

data class VisionAnalysisResult(
    val sourceLabel: String,
    val prompt: String,
    val response: String,
    val jpegBytes: ByteArray,
    val modelUsed: String? = null,
    val isError: Boolean = false,
    val timestamp: Long = System.currentTimeMillis(),
)

data class VexaraUiState(
    val messages: List<ChatMessage> = emptyList(),
    val memories: List<MemoryItem> = emptyList(),
    val tasks: List<TaskPlan> = emptyList(),
    val settings: VexaraSettings = VexaraSettings(),
    val apiKeyStatus: ApiKeyStatus = ApiKeyStatus(),
    val voiceState: VoiceState = VoiceState.Idle,
    val ttsAvailability: TtsAvailabilityStatus = TtsAvailabilityStatus(),
    val availableModels: List<GeminiModelOption> = ModelCatalog.curatedModels,
    val isVerifyingModels: Boolean = false,
    val isSending: Boolean = false,
    val pendingAction: PhoneActionRequest? = null,
    val pendingMemorySuggestion: ParsedMemorySuggestion? = null,
    val permissionStatus: PermissionStatusSnapshot = PermissionStatusSnapshot(
        audioGranted = false,
        cameraGranted = false,
        cameraHardwareAvailable = true,
        notificationsGranted = false,
        writeSettingsGranted = false,
        speechRecognitionAvailable = false,
    ),
    val telemetry: DeviceTelemetrySnapshot = DeviceTelemetrySnapshot(),
    val screenShareState: ScreenShareState = ScreenShareState(),
    val lastVisionResult: VisionAnalysisResult? = null,
    val inputText: String = "",
)

class VexaraViewModel(
    private val container: VexaraContainer,
) : ViewModel() {

    @Volatile private var voiceSessionRequested = false

    private val _inputText = MutableStateFlow("")
    private val _isSending = MutableStateFlow(false)
    private val _isVerifyingModels = MutableStateFlow(false)
    private val _availableModels = MutableStateFlow(ModelCatalog.curatedModels)
    private val _pendingAction = MutableStateFlow<PhoneActionRequest?>(null)
    private val _pendingMemory = MutableStateFlow<ParsedMemorySuggestion?>(null)
    private val _permissions = MutableStateFlow(container.phoneAgent.getPermissionStatusSnapshot())
    private val _telemetry = MutableStateFlow(container.phoneAgent.getDeviceTelemetrySnapshot())
    private val _lastVisionResult = MutableStateFlow<VisionAnalysisResult?>(null)

    private val _events = MutableSharedFlow<String>(extraBufferCapacity = 10)
    val events = _events.asSharedFlow()

    private val coreDataFlow = combine(
        container.chatRepository.messages,
        container.memoryRepository.memories,
        container.taskRepository.tasks,
        container.settingsRepository.settings,
        container.apiKeyStore.status,
    ) { messages, memories, tasks, settings, keyStatus ->
        CoreDataSnapshot(messages, memories, tasks, settings, keyStatus)
    }

    private val runtimeFlow = combine(
        container.voiceController.voiceState,
        container.voiceController.ttsAvailability,
        _availableModels,
        _isVerifyingModels,
        _isSending,
    ) { voiceState, ttsAvail, models, verifying, sending ->
        RuntimeSnapshot(voiceState, ttsAvail, models, verifying, sending)
    }

    private val interactionFlow = combine(
        _pendingAction,
        _pendingMemory,
        _permissions,
        _telemetry,
        _inputText,
    ) { action, memory, perms, telemetry, input ->
        InteractionSnapshot(action, memory, perms, telemetry, input)
    }

    private val mediaFlow = combine(
        container.screenShareSessionManager.state,
        _lastVisionResult,
    ) { screenShare, visionResult ->
        MediaSnapshot(screenShare, visionResult)
    }

    val uiState: StateFlow<VexaraUiState> = combine(
        coreDataFlow,
        runtimeFlow,
        interactionFlow,
        mediaFlow,
    ) { core, runtime, interaction, media ->
        VexaraUiState(
            messages = core.messages,
            memories = core.memories,
            tasks = core.tasks,
            settings = core.settings,
            apiKeyStatus = core.apiKeyStatus,
            voiceState = runtime.voiceState,
            ttsAvailability = runtime.ttsAvailability,
            availableModels = runtime.availableModels,
            isVerifyingModels = runtime.isVerifyingModels,
            isSending = runtime.isSending,
            pendingAction = interaction.pendingAction,
            pendingMemorySuggestion = interaction.pendingMemory,
            permissionStatus = interaction.permissions,
            telemetry = interaction.telemetry,
            screenShareState = media.screenShareState,
            lastVisionResult = media.lastVisionResult,
            inputText = interaction.inputText,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5000),
        initialValue = VexaraUiState(
            permissionStatus = container.phoneAgent.getPermissionStatusSnapshot(),
            telemetry = container.phoneAgent.getDeviceTelemetrySnapshot(),
        ),
    )

    init {
        viewModelScope.launch {
            container.memoryRepository.ensureDefaultOwnerMemories()
        }
        viewModelScope.launch {
            container.settingsRepository.settings.collect { settings ->
                container.voiceController.updateSettings(
                    continuousMode = settings.continuousConversation,
                    languageMode = settings.voiceLanguageMode,
                    speechRate = settings.speechRate,
                    speechPitch = settings.speechPitch,
                )
            }
        }
        // Battery-efficient 30-second telemetry refresh for live clock, battery, and network indicator
        viewModelScope.launch {
            while (isActive) {
                _telemetry.value = container.phoneAgent.getDeviceTelemetrySnapshot()
                delay(30_000L)
            }
        }
    }

    fun refreshPermissionsAndTts() {
        _permissions.value = container.phoneAgent.getPermissionStatusSnapshot()
        _telemetry.value = container.phoneAgent.getDeviceTelemetrySnapshot()
        container.voiceController.refreshTtsStatus()
    }

    fun onInputTextChanged(text: String) {
        _inputText.value = text
    }

    fun sendTextMessage(customText: String? = null) {
        val text = (customText ?: _inputText.value).trim()
        if (text.isBlank() || _isSending.value) return
        if (customText == null) {
            _inputText.value = ""
        }
        processUserTurn(text, fromVoice = false)
    }

    fun startAiVoice(hasAudioPermission: Boolean) {
        refreshPermissionsAndTts()
        if (_isSending.value) {
            _events.tryEmit("VEXARA is processing your request...")
            return
        }
        voiceSessionRequested = true
        val settings = uiState.value.settings
        container.voiceController.updateSettings(
            continuousMode = true,
            languageMode = settings.voiceLanguageMode,
            speechRate = settings.speechRate,
            speechPitch = settings.speechPitch,
        )
        viewModelScope.launch {
            container.settingsRepository.setContinuousConversation(true)
        }
        val permCheck = { container.phoneAgent.getPermissionStatusSnapshot().audioGranted }
        container.voiceController.startListening(
            hasAudioPermission = hasAudioPermission,
            hasAudioPermissionProvider = permCheck,
        ) { transcript ->
            processUserTurn(transcript, fromVoice = true)
        }
    }

    fun onAppResumed() {
        if (!voiceSessionRequested || _isSending.value) return
        refreshPermissionsAndTts()
        val settings = uiState.value.settings
        container.voiceController.updateSettings(
            continuousMode = true,
            languageMode = settings.voiceLanguageMode,
            speechRate = settings.speechRate,
            speechPitch = settings.speechPitch,
        )
        val allowed = container.phoneAgent.getPermissionStatusSnapshot().audioGranted
        if (allowed) {
            val permCheck = { container.phoneAgent.getPermissionStatusSnapshot().audioGranted }
            container.voiceController.startListening(
                hasAudioPermission = true,
                hasAudioPermissionProvider = permCheck,
            ) { transcript ->
                processUserTurn(transcript, fromVoice = true)
            }
        }
    }

    fun stopAiCompletely() {
        voiceSessionRequested = false
        viewModelScope.launch {
            container.settingsRepository.setContinuousConversation(false)
        }
        container.voiceController.stopListeningManually()
        container.voiceController.stopSpeaking()
        container.voiceController.resetToIdle()
    }

    fun toggleMicrophone(hasAudioPermission: Boolean) {
        refreshPermissionsAndTts()
        if (_isSending.value) {
            _events.tryEmit("Please wait for VEXARA's current response to finish.")
            return
        }
        val permCheck = { container.phoneAgent.getPermissionStatusSnapshot().audioGranted }
        when (uiState.value.voiceState) {
            is VoiceState.Listening -> container.voiceController.stopListeningManually()
            is VoiceState.Speaking -> {
                container.voiceController.stopSpeaking()
                container.voiceController.startListening(
                    hasAudioPermission = hasAudioPermission,
                    hasAudioPermissionProvider = permCheck,
                ) { transcript ->
                    processUserTurn(transcript, fromVoice = true)
                }
            }
            else -> {
                container.voiceController.startListening(
                    hasAudioPermission = hasAudioPermission,
                    hasAudioPermissionProvider = permCheck,
                ) { transcript ->
                    processUserTurn(transcript, fromVoice = true)
                }
            }
        }
    }

    fun stopSpeaking() {
        container.voiceController.stopSpeaking()
    }

    fun speakMessage(text: String) {
        val permCheck = { container.phoneAgent.getPermissionStatusSnapshot().audioGranted }
        container.voiceController.speakAssistantReply(
            text = text,
            hasAudioPermissionProvider = permCheck,
        ) { transcript ->
            processUserTurn(transcript, fromVoice = true)
        }
    }

    fun toggleContinuousConversation(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setContinuousConversation(enabled)
            _events.tryEmit(
                if (enabled) "Continuous Bangla voice mode enabled" else "Continuous voice mode paused"
            )
        }
    }

    fun analyzeCameraFrame(prompt: String, jpegBytes: ByteArray) {
        if (_isSending.value) {
            _events.tryEmit("VEXARA is busy analyzing another request.")
            return
        }
        runVisionTurn(
            sourceLabel = "Live Camera",
            prompt = prompt,
            jpegBytes = jpegBytes,
        )
    }

    fun analyzeCurrentScreenShare(prompt: String) {
        if (_isSending.value) {
            _events.tryEmit("VEXARA is busy analyzing another request.")
            return
        }
        if (!container.screenShareSessionManager.state.value.isActive) {
            _events.tryEmit("Start Screen Share first so VEXARA can capture the active screen.")
            return
        }
        val frameBytes = container.screenShareSessionManager.captureCurrentFrameJpeg()
        if (frameBytes == null || frameBytes.isEmpty()) {
            _events.tryEmit("No rendered screen frame available yet. Try switching screens briefly and retry.")
            return
        }
        runVisionTurn(
            sourceLabel = "Screen Share",
            prompt = prompt,
            jpegBytes = frameBytes,
        )
    }

    fun onScreenShareConsentResult(context: Context, resultCode: Int, data: Intent?) {
        if (resultCode != android.app.Activity.RESULT_OK || data == null) {
            container.screenShareSessionManager.markSessionError("Screen share consent was cancelled by user.")
            _events.tryEmit("Screen share permission cancelled.")
            return
        }
        val intent = VexaraScreenShareService.createStartIntent(context, resultCode, data)
        ContextCompat.startForegroundService(context, intent)
        _events.tryEmit("Screen sharing started with Android MediaProjection.")
    }

    fun stopScreenSharing(context: Context) {
        container.screenShareSessionManager.requestStop()
        runCatching {
            context.startService(VexaraScreenShareService.createStopIntent(context))
        }
        _events.tryEmit("Screen sharing stopped.")
    }

    private fun runVisionTurn(
        sourceLabel: String,
        prompt: String,
        jpegBytes: ByteArray,
    ) {
        val cleanPrompt = prompt.trim().ifBlank {
            if (sourceLabel == "Screen Share") {
                "এই স্ক্রিনে কী দেখা যাচ্ছে তা বাংলায় সংক্ষেপে বুঝিয়ে বলো।"
            } else {
                "এই ক্যামেরার ছবিতে কী আছে তা বাংলায় বিস্তারিত বলো।"
            }
        }
        viewModelScope.launch {
            _isSending.value = true
            container.voiceController.markProcessing("$sourceLabel Analysis")
            try {
                val result = container.orchestrator.handleVisionAnalysis(
                    sourceLabel = sourceLabel,
                    promptText = cleanPrompt,
                    jpegBytes = jpegBytes,
                )
                handleOrchestratorOutcome(result, fromVoice = false)
                _lastVisionResult.value = VisionAnalysisResult(
                    sourceLabel = sourceLabel,
                    prompt = cleanPrompt,
                    response = result.replyText ?: result.errorBanner ?: "Analysis complete.",
                    jpegBytes = jpegBytes,
                    modelUsed = result.activeModelId,
                    isError = result.errorBanner != null,
                )
            } finally {
                _isSending.value = false
            }
        }
    }

    fun confirmPendingAction() {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        viewModelScope.launch {
            val outcome = container.orchestrator.confirmAndExecuteAction(action)
            if (outcome.opensWriteSettingsScreen) {
                container.phoneAgent.openWriteSettingsPermissionScreen()
            }
            refreshPermissionsAndTts()
        }
    }

    fun dismissPendingAction() {
        val action = _pendingAction.value ?: return
        _pendingAction.value = null
        viewModelScope.launch {
            container.orchestrator.declineAction(action)
        }
    }

    fun approvePendingMemory() {
        val suggestion = _pendingMemory.value ?: return
        _pendingMemory.value = null
        viewModelScope.launch {
            val result = container.orchestrator.approveMemorySuggestion(suggestion)
            result.onSuccess {
                _events.tryEmit("Memory saved: ${suggestion.title}")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Could not save memory.")
            }
        }
    }

    fun dismissPendingMemory() {
        _pendingMemory.value = null
    }

    fun saveApiKey(rawKey: String) {
        viewModelScope.launch {
            val result = container.apiKeyStore.saveApiKey(rawKey)
            result.onSuccess {
                container.geminiApiClient.invalidateCache()
                _events.tryEmit("API key encrypted and stored in Android Keystore.")
                verifyApiKeyAndModels(forceRefresh = true)
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Invalid API key format.")
            }
        }
    }

    fun clearApiKey() {
        viewModelScope.launch {
            container.apiKeyStore.clearApiKey()
            container.geminiApiClient.invalidateCache()
            _availableModels.value = ModelCatalog.curatedModels
            _events.tryEmit("API key deleted from secure storage.")
        }
    }

    fun verifyApiKeyAndModels(forceRefresh: Boolean = true) {
        if (_isVerifyingModels.value) return
        viewModelScope.launch {
            _isVerifyingModels.value = true
            try {
                val key = container.apiKeyStore.getDecryptedApiKey()
                if (key.isNullOrBlank()) {
                    _events.tryEmit("Please save your Gemini API key first.")
                    return@launch
                }
                val models = container.geminiApiClient.verifyAvailableModels(key, forceRefresh = forceRefresh)
                container.apiKeyStore.markVerified()
                _availableModels.value = models
                val selected = uiState.value.settings.selectedModelId
                if (models.none { it.id == selected }) {
                    val best = models.first()
                    container.settingsRepository.setSelectedModel(best.id)
                    _events.tryEmit("Verified ${models.size} models. Switched to ${best.displayName}.")
                } else {
                    _events.tryEmit("Verified ${models.size} live Gemini models.")
                }
            } catch (e: Exception) {
                _events.tryEmit(e.message ?: "Could not verify Gemini models.")
            } finally {
                _isVerifyingModels.value = false
            }
        }
    }

    fun selectModel(modelId: String) {
        viewModelScope.launch {
            container.settingsRepository.setSelectedModel(modelId)
            _events.tryEmit("Model updated to $modelId")
        }
    }

    fun setVoiceLanguageMode(mode: VoiceLanguageMode) {
        viewModelScope.launch {
            container.settingsRepository.setVoiceLanguageMode(mode)
        }
    }

    fun setSpeechRate(rate: Float) {
        viewModelScope.launch {
            container.settingsRepository.setSpeechRate(rate)
        }
    }

    fun setSpeechPitch(pitch: Float) {
        viewModelScope.launch {
            container.settingsRepository.setSpeechPitch(pitch)
        }
    }

    fun setAutoSpeakReplies(enabled: Boolean) {
        viewModelScope.launch {
            container.settingsRepository.setAutoSpeakReplies(enabled)
        }
    }

    fun setOwnerPreferredName(name: String) {
        viewModelScope.launch {
            container.settingsRepository.setOwnerPreferredName(name)
            _events.tryEmit("Owner greeting updated.")
        }
    }

    fun setSoulPersona(persona: SoulPersona) {
        viewModelScope.launch {
            container.settingsRepository.setSoulPersona(persona)
            _events.tryEmit("VEXARA Soul persona set to ${persona.displayName}.")
        }
    }

    fun setResponseCreativity(value: Float) {
        viewModelScope.launch {
            container.settingsRepository.setResponseCreativity(value)
        }
    }

    fun saveSoulConfiguration(ownerName: String, customDirective: String) {
        viewModelScope.launch {
            container.settingsRepository.setOwnerPreferredName(ownerName)
            val result = container.settingsRepository.setCustomSoulDirective(customDirective)
            result.onSuccess {
                _events.tryEmit("VEXARA Soul Matrix updated.")
            }.onFailure { err ->
                _events.tryEmit(err.message ?: "Could not save Soul directive.")
            }
        }
    }

    fun testBanglaVoice() {
        val sample = "নমস্কার ${uiState.value.settings.ownerPreferredName}, আমি ভেক্সারা এআই ৩.০। বাংলা ভয়েস ও সিস্টেম সঠিকভাবে কাজ করছে।"
        speakMessage(sample)
    }

    fun openAndroidTtsSettings() {
        container.phoneAgent.openTtsSettings()
    }

    fun openWriteSettingsPermission() {
        container.phoneAgent.openWriteSettingsPermissionScreen()
    }

    fun saveCustomMemory(category: MemoryCategory, title: String, content: String, importance: Int) {
        viewModelScope.launch {
            container.memoryRepository.saveMemory(category, title, content, importance, isUserApproved = true)
                .onSuccess { _events.tryEmit("Memory saved.") }
                .onFailure { _events.tryEmit(it.message ?: "Unable to save memory.") }
        }
    }

    fun updateMemory(item: MemoryItem) {
        viewModelScope.launch {
            container.memoryRepository.updateMemory(item)
                .onSuccess { _events.tryEmit("Memory updated.") }
                .onFailure { _events.tryEmit(it.message ?: "Unable to update memory.") }
        }
    }

    fun deleteMemory(id: Long) {
        viewModelScope.launch {
            container.memoryRepository.deleteMemory(id)
            _events.tryEmit("Memory deleted.")
        }
    }

    fun clearAllMemories() {
        viewModelScope.launch {
            container.memoryRepository.clearAllMemories()
            container.memoryRepository.ensureDefaultOwnerMemories()
            _events.tryEmit("Custom memories cleared (owner defaults preserved).")
        }
    }

    fun clearChatHistory() {
        viewModelScope.launch {
            container.chatRepository.clearHistory()
            _pendingAction.value = null
            _pendingMemory.value = null
            _lastVisionResult.value = null
            _events.tryEmit("Conversation history cleared.")
        }
    }

    fun createManualTaskPlan(title: String, goal: String, rawSteps: String) {
        val steps = rawSteps.lines().map { it.trim() }.filter { it.isNotBlank() }
        if (title.isBlank() || steps.isEmpty()) {
            _events.tryEmit("Provide a task title and at least one step.")
            return
        }
        viewModelScope.launch {
            container.taskRepository.createTaskPlan(title, goal.ifBlank { title }, steps)
            _events.tryEmit("Task plan created.")
        }
    }

    fun toggleTaskStep(stepId: Long) {
        viewModelScope.launch {
            container.taskRepository.toggleStep(stepId)
        }
    }

    fun deleteTask(taskId: Long) {
        viewModelScope.launch {
            container.taskRepository.deleteTask(taskId)
        }
    }

    private fun processUserTurn(text: String, fromVoice: Boolean) {
        viewModelScope.launch {
            _isSending.value = true
            container.voiceController.markProcessing(text)
            try {
                val result = container.orchestrator.handleUserInput(text)
                handleOrchestratorOutcome(result, fromVoice = fromVoice)
            } finally {
                _isSending.value = false
            }
        }
    }

    private fun handleOrchestratorOutcome(result: OrchestratorTurnResult, fromVoice: Boolean) {
        if (result.verifiedModels.isNotEmpty()) {
            _availableModels.value = result.verifiedModels
        }
        _pendingAction.value = result.pendingAction
        _pendingMemory.value = result.pendingMemory

        if (result.createdTaskTitle != null) {
            _events.tryEmit("Task Plan created: ${result.createdTaskTitle}")
        }

        val shouldSpeak = (fromVoice || uiState.value.settings.autoSpeakReplies) &&
            !result.speakText.isNullOrBlank()

        if (shouldSpeak && result.speakText != null) {
            val permCheck = { container.phoneAgent.getPermissionStatusSnapshot().audioGranted }
            container.voiceController.speakAssistantReply(
                text = result.speakText,
                hasAudioPermissionProvider = permCheck,
            ) { nextTranscript ->
                processUserTurn(nextTranscript, fromVoice = true)
            }
        } else {
            container.voiceController.resetToIdle()
        }
    }

    override fun onCleared() {
        super.onCleared()
        container.voiceController.release()
    }

    class Factory(private val container: VexaraContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return VexaraViewModel(container) as T
        }
    }

    private data class CoreDataSnapshot(
        val messages: List<ChatMessage>,
        val memories: List<MemoryItem>,
        val tasks: List<TaskPlan>,
        val settings: VexaraSettings,
        val apiKeyStatus: ApiKeyStatus,
    )

    private data class RuntimeSnapshot(
        val voiceState: VoiceState,
        val ttsAvailability: TtsAvailabilityStatus,
        val availableModels: List<GeminiModelOption>,
        val isVerifyingModels: Boolean,
        val isSending: Boolean,
    )

    private data class InteractionSnapshot(
        val pendingAction: PhoneActionRequest?,
        val pendingMemory: ParsedMemorySuggestion?,
        val permissions: PermissionStatusSnapshot,
        val telemetry: DeviceTelemetrySnapshot,
        val inputText: String,
    )

    private data class MediaSnapshot(
        val screenShareState: ScreenShareState,
        val lastVisionResult: VisionAnalysisResult?,
    )
}
