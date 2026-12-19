package com.paisen.koe.ui.feature.home

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.paisen.koe.audio.AudioCaptureManager
import com.paisen.koe.audio.AudioCaptureResult
import com.paisen.koe.data.repository.KoeRepository
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.model.HomeStats
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.domain.model.UserSettings
import com.paisen.koe.domain.pipeline.DictationContext
import com.paisen.koe.domain.pipeline.DictationPipeline
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.KoeFailure
import com.paisen.koe.service.PermissionStatus
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableList
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Immutable UI state for HomeScreen. */
@Immutable
data class HomeUiState(
    val bubbleEnabled: Boolean = false,
    val activeStyle: StylePreset = GroqCatalog.builtInStyles.first(),
    val selectedLanguages: ImmutableSet<String> = persistentSetOf("auto"),
    val availableStyles: ImmutableList<StylePreset> = GroqCatalog.builtInStyles.toImmutableList(),
    val stats: HomeStats = HomeStats(),
    val recentDictations: ImmutableList<DictationEntry> = persistentListOf(),
    val sandboxText: String = "",
    val isRecordingSandbox: Boolean = false,
    val isProcessingSandbox: Boolean = false,
    val sandboxAmplitude: Float = 0f,
    val sandboxStatus: String? = null,
    val permissions: PermissionStatus = PermissionStatus(false, false, false, true),
)

/** One-shot events emitted by HomeViewModel. */
sealed interface HomeEffect {
    data class ShowMessage(val text: String) : HomeEffect
    data class CopyText(val text: String) : HomeEffect
    data object RequestOverlayPermission : HomeEffect
    data object RequestMicPermission : HomeEffect
    data object RequestNotificationPermission : HomeEffect
    data object StartBubbleService : HomeEffect
    data object StopBubbleService : HomeEffect
}

/** Coordinates Home dashboard stats, floating bubble toggle, and live dictation sandbox. */
class HomeViewModel(
    private val repository: KoeRepository,
    private val audioCaptureManager: AudioCaptureManager,
    private val dictationPipeline: DictationPipeline,
) : ViewModel() {

    private data class SandboxLocalState(
        val text: String = "",
        val isRecording: Boolean = false,
        val isProcessing: Boolean = false,
        val status: String? = null,
        val permissions: PermissionStatus = PermissionStatus(false, false, false, true),
    )

    private val localState = MutableStateFlow(SandboxLocalState())
    private val _effects = Channel<HomeEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<HomeUiState> = combine(
        repository.settingsFlow,
        repository.stylesFlow,
        repository.statsFlow,
        repository.recentDictationsFlow,
        combine(localState, audioCaptureManager.amplitude) { local, amp -> local to amp },
    ) { settings, styles, stats, recent, (local, amp) ->
        val activeStyle = styles.firstOrNull { it.id == settings.activeStyleId }
            ?: styles.firstOrNull()
            ?: GroqCatalog.builtInStyles.first()
        HomeUiState(
            bubbleEnabled = settings.bubbleEnabled,
            activeStyle = activeStyle,
            selectedLanguages = settings.selectedLanguages,
            availableStyles = styles.toImmutableList(),
            stats = stats,
            recentDictations = recent.toImmutableList(),
            sandboxText = local.text,
            isRecordingSandbox = local.isRecording,
            isProcessingSandbox = local.isProcessing,
            sandboxAmplitude = if (local.isRecording) amp else 0f,
            sandboxStatus = local.status,
            permissions = local.permissions,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = HomeUiState(),
    )

    fun onPermissionsUpdated(status: PermissionStatus) {
        localState.update { it.copy(permissions = status) }
    }

    fun onToggleBubble(enable: Boolean) {
        viewModelScope.launch {
            if (!enable) {
                repository.setBubbleEnabled(false)
                _effects.send(HomeEffect.StopBubbleService)
                return@launch
            }
            val perms = localState.value.permissions
            when {
                !perms.microphoneGranted -> _effects.send(HomeEffect.RequestMicPermission)
                !perms.overlayGranted -> _effects.send(HomeEffect.RequestOverlayPermission)
                else -> {
                    if (!perms.notificationsGranted) {
                        _effects.send(HomeEffect.RequestNotificationPermission)
                    }
                    repository.setBubbleEnabled(true)
                    _effects.send(HomeEffect.StartBubbleService)
                }
            }
        }
    }

    fun onSelectStyle(styleId: String) {
        viewModelScope.launch {
            repository.setActiveStyle(styleId)
        }
    }

    fun onToggleLanguage(code: String) {
        viewModelScope.launch {
            val current = repository.currentSettings().selectedLanguages
            val updated = GroqCatalog.toggleLanguageSelection(current, code)
            repository.setSelectedLanguages(updated)
        }
    }

    fun onSandboxTextChanged(text: String) {
        localState.update { it.copy(text = text, status = null) }
    }

    fun onToggleSandboxRecording() {
        if (localState.value.isProcessing) return
        if (localState.value.isRecording) {
            stopAndTranscribeSandbox()
        } else {
            startSandboxRecording()
        }
    }

    fun onCopyRecent(text: String) {
        viewModelScope.launch {
            _effects.send(HomeEffect.CopyText(text))
            _effects.send(HomeEffect.ShowMessage("Copied to clipboard"))
        }
    }

    private fun startSandboxRecording() {
        if (!localState.value.permissions.microphoneGranted) {
            viewModelScope.launch { _effects.send(HomeEffect.RequestMicPermission) }
            return
        }
        val started = audioCaptureManager.start(viewModelScope)
        if (started.isSuccess) {
            localState.update { it.copy(isRecording = true, status = "Listening...") }
        } else {
            localState.update {
                it.copy(status = started.exceptionOrNull()?.message ?: "Mic unavailable")
            }
        }
    }

    private fun stopAndTranscribeSandbox() {
        viewModelScope.launch {
            val settings = repository.currentSettings()
            localState.update {
                it.copy(isRecording = false, isProcessing = true, status = "Transcribing...")
            }
            val capture = audioCaptureManager.stopAndEncode(settings.audioFormat)
            when (capture) {
                AudioCaptureResult.TooShort -> {
                    localState.update {
                        it.copy(isProcessing = false, status = "Hold slightly longer")
                    }
                }
                is AudioCaptureResult.Failed -> {
                    localState.update {
                        it.copy(isProcessing = false, status = capture.message)
                    }
                }
                is AudioCaptureResult.Recorded -> executeSandboxPipeline(capture, settings)
            }
        }
    }

    private suspend fun executeSandboxPipeline(
        capture: AudioCaptureResult.Recorded,
        settings: UserSettings,
    ) {
        val result = dictationPipeline.execute(
            context = DictationContext(
                audioBytes = capture.bytes,
                fileName = capture.fileName,
                mimeType = capture.mimeType,
                sttModel = settings.sttModel,
                cleanupModel = settings.cleanupModel,
                selectedLanguages = settings.selectedLanguages,
                activeStyleId = settings.activeStyleId,
                appPackage = null,
                appLabel = "Koe Sandbox",
                dictionary = repository.currentDictionary(),
                snippets = repository.currentSnippets(),
                styles = repository.currentStyles(),
                appMappings = emptyList(),
            ),
            onStageChanged = { stage ->
                localState.update { it.copy(status = stage.label) }
            },
        )
        result.onSuccess { output ->
            repository.saveDictation(output.entry)
            val latency = output.entry.sttMs + output.entry.llmMs
            localState.update { current ->
                val prefix = if (current.text.isBlank()) "" else "${current.text.trimEnd()}\n"
                current.copy(
                    text = prefix + output.entry.finalText,
                    isProcessing = false,
                    status = "${output.entry.wordCount} words · ${latency} ms",
                )
            }
        }.onFailure { err ->
            val msg = (err as? KoeFailure)?.userMessage ?: (err.message ?: "Dictation failed")
            localState.update { it.copy(isProcessing = false, status = msg) }
        }
    }

    class Factory(
        private val repository: KoeRepository,
        private val audioCaptureManager: AudioCaptureManager,
        private val dictationPipeline: DictationPipeline,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return HomeViewModel(repository, audioCaptureManager, dictationPipeline) as T
        }
    }
}
