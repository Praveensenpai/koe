package com.paisen.koe.ui.feature.settings

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.paisen.koe.data.repository.KoeRepository
import com.paisen.koe.domain.model.AudioFormat
import com.paisen.koe.domain.model.BubbleVisibilityMode
import com.paisen.koe.domain.model.UserSettings
import com.paisen.koe.domain.provider.CleanupProvider
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.KoeFailure
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Immutable UI state for SettingsScreen. */
@Immutable
data class SettingsUiState(
    val settings: UserSettings = UserSettings(),
    val maskedApiKey: String = "Not set",
    val isVerifyingKey: Boolean = false,
    val keyDialogError: String? = null,
)

/** One-shot events from SettingsViewModel. */
sealed interface SettingsEffect {
    data class ShowMessage(val message: String) : SettingsEffect
    data class ExportJsonReady(val fileName: String, val json: String) : SettingsEffect
    data object CloseKeyDialog : SettingsEffect
}

/** Coordinates Groq model/audio/bubble preferences, API key re-verification, and JSON backups. */
class SettingsViewModel(
    private val repository: KoeRepository,
    private val cleanupProvider: CleanupProvider,
) : ViewModel() {

    private data class KeyVerifyState(
        val isVerifying: Boolean = false,
        val error: String? = null,
    )

    private val verifyState = MutableStateFlow(KeyVerifyState())
    private val _effects = Channel<SettingsEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    val uiState: StateFlow<SettingsUiState> = combine(
        repository.settingsFlow,
        repository.apiKeyFlow,
        verifyState,
    ) { settings, apiKey, verify ->
        SettingsUiState(
            settings = settings,
            maskedApiKey = maskApiKey(apiKey),
            isVerifyingKey = verify.isVerifying,
            keyDialogError = verify.error,
        )
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = SettingsUiState(),
    )

    fun onVerifyAndSaveKey(newKey: String) {
        val trimmed = newKey.trim()
        if (trimmed.isEmpty()) {
            verifyState.update { it.copy(error = "Enter a Groq API key") }
            return
        }
        viewModelScope.launch {
            verifyState.update { KeyVerifyState(isVerifying = true, error = null) }
            val result = cleanupProvider.verifyApiKey(trimmed)
            result.onSuccess {
                repository.saveApiKey(trimmed)
                verifyState.value = KeyVerifyState()
                _effects.send(SettingsEffect.CloseKeyDialog)
                _effects.send(SettingsEffect.ShowMessage("Groq key verified"))
            }.onFailure { err ->
                val msg = (err as? KoeFailure)?.userMessage ?: "No internet connection"
                verifyState.update { KeyVerifyState(isVerifying = false, error = msg) }
            }
        }
    }

    fun onReverifyCurrentKey() {
        val current = repository.getApiKey()
        if (current.isNullOrBlank()) {
            viewModelScope.launch { _effects.send(SettingsEffect.ShowMessage("No Groq key saved")) }
            return
        }
        onVerifyAndSaveKey(current)
    }

    fun onClearKeyError() {
        verifyState.update { it.copy(error = null) }
    }

    fun setSttModel(model: String) {
        viewModelScope.launch { repository.setSttModel(model) }
    }

    fun setCleanupModel(model: String) {
        viewModelScope.launch { repository.setCleanupModel(model) }
    }

    fun toggleLanguage(code: String) {
        viewModelScope.launch {
            val current = repository.currentSettings().selectedLanguages
            val updated = GroqCatalog.toggleLanguageSelection(current, code)
            repository.setSelectedLanguages(updated)
        }
    }

    fun setAudioFormat(format: AudioFormat) {
        viewModelScope.launch { repository.setAudioFormat(format) }
    }

    fun setBubbleVisibilityMode(mode: BubbleVisibilityMode) {
        viewModelScope.launch { repository.setBubbleVisibilityMode(mode) }
    }

    fun setBubbleShrinkWhenIdle(enabled: Boolean) {
        viewModelScope.launch { repository.setBubbleShrinkWhenIdle(enabled) }
    }

    fun setBubbleEdgeSnap(enabled: Boolean) {
        viewModelScope.launch { repository.setBubbleEdgeSnap(enabled) }
    }

    fun setHapticsEnabled(enabled: Boolean) {
        viewModelScope.launch { repository.setHapticsEnabled(enabled) }
    }

    fun exportLibrary() {
        viewModelScope.launch {
            val payload = repository.exportLibraryJson()
            _effects.send(SettingsEffect.ExportJsonReady("koe-library-backup.json", payload))
        }
    }

    fun importLibrary(rawJson: String) {
        viewModelScope.launch {
            val result = repository.importLibraryJson(rawJson)
            result.onSuccess { count ->
                _effects.send(SettingsEffect.ShowMessage("Imported $count items"))
            }.onFailure {
                _effects.send(SettingsEffect.ShowMessage("Invalid backup JSON"))
            }
        }
    }

    private fun maskApiKey(key: String?): String {
        val raw = key?.trim().orEmpty()
        if (raw.isEmpty()) return "Not set"
        if (raw.length <= 10) return "gsk_****"
        return "${raw.take(7)}...${raw.takeLast(4)}"
    }

    class Factory(
        private val repository: KoeRepository,
        private val cleanupProvider: CleanupProvider,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SettingsViewModel(repository, cleanupProvider) as T
        }
    }
}
