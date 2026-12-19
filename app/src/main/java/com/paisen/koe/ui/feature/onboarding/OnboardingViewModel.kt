package com.paisen.koe.ui.feature.onboarding

import androidx.compose.runtime.Immutable
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.paisen.koe.data.repository.KoeRepository
import com.paisen.koe.domain.provider.CleanupProvider
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.KoeFailure
import com.paisen.koe.domain.provider.LanguageFamily
import com.paisen.koe.service.PermissionStatus
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** Immutable UI state for Onboarding Step 1 (Groq API key setup). */
@Immutable
data class OnboardingKeyUiState(
    val apiKeyInput: String = "",
    val clipboardGroqKey: String? = null,
    val isVerifying: Boolean = false,
    val errorMessage: String? = null,
)

/** Immutable UI state for Onboarding Steps 2–4 (Permissions, Auto Paste, Languages). */
@Immutable
data class OnboardingPermissionsUiState(
    val permissions: PermissionStatus = PermissionStatus(
        microphoneGranted = false,
        overlayGranted = false,
        accessibilityEnabled = false,
        notificationsGranted = true,
    ),
    val selectedLanguages: ImmutableSet<String> = persistentSetOf("auto"),
) {
    val canProceedFromPermissions: Boolean
        get() = permissions.microphoneGranted

    val canProceedFromAutoPaste: Boolean
        get() = permissions.accessibilityEnabled

    val canStart: Boolean
        get() = permissions.microphoneGranted && permissions.accessibilityEnabled
}

/** One-shot navigation events from onboarding flows. */
sealed interface OnboardingEffect {
    data object ProceedToPermissions : OnboardingEffect
    data object ProceedToAutoPaste : OnboardingEffect
    data object ProceedToLanguages : OnboardingEffect
    data object ProceedToHome : OnboardingEffect
}

/** Coordinates live Groq key verification, permissions, Auto Paste, and language onboarding. */
class OnboardingViewModel(
    private val repository: KoeRepository,
    private val cleanupProvider: CleanupProvider,
) : ViewModel() {

    private val _keyState = MutableStateFlow(
        OnboardingKeyUiState(apiKeyInput = repository.getApiKey().orEmpty()),
    )
    val keyState: StateFlow<OnboardingKeyUiState> = _keyState.asStateFlow()

    private val _permState = MutableStateFlow(OnboardingPermissionsUiState())
    val permState: StateFlow<OnboardingPermissionsUiState> = _permState.asStateFlow()

    private val _effects = Channel<OnboardingEffect>(Channel.BUFFERED)
    val effects = _effects.receiveAsFlow()

    fun onKeyChanged(value: String) {
        _keyState.update { it.copy(apiKeyInput = value, errorMessage = null) }
    }

    fun onClipboardKeyDetected(candidate: String?) {
        val valid = candidate?.trim()?.takeIf { it.startsWith("gsk_") && it.length >= 20 }
        _keyState.update { it.copy(clipboardGroqKey = valid) }
    }

    fun onApplyClipboardKey() {
        val candidate = _keyState.value.clipboardGroqKey ?: return
        _keyState.update {
            it.copy(
                apiKeyInput = candidate,
                clipboardGroqKey = null,
                errorMessage = null,
            )
        }
    }

    fun onVerifyAndContinue() {
        val key = _keyState.value.apiKeyInput.trim()
        if (key.isEmpty()) {
            _keyState.update { it.copy(errorMessage = "Enter a Groq API key") }
            return
        }
        viewModelScope.launch {
            _keyState.update { it.copy(isVerifying = true, errorMessage = null) }
            val result = cleanupProvider.verifyApiKey(key)
            result.onSuccess {
                repository.saveApiKey(key)
                _keyState.update { it.copy(isVerifying = false, errorMessage = null) }
                _effects.send(OnboardingEffect.ProceedToPermissions)
            }.onFailure { err ->
                val msg = (err as? KoeFailure)?.userMessage ?: "No internet connection"
                _keyState.update { it.copy(isVerifying = false, errorMessage = msg) }
            }
        }
    }

    fun onPermissionsRefreshed(status: PermissionStatus) {
        _permState.update { it.copy(permissions = status) }
    }

    fun onToggleLanguage(code: String) {
        val updated = GroqCatalog.toggleLanguageSelection(
            current = _permState.value.selectedLanguages,
            code = code,
        )
        _permState.update { it.copy(selectedLanguages = updated) }
        viewModelScope.launch { repository.setSelectedLanguages(updated) }
    }

    fun onToggleLanguageFamily(family: LanguageFamily) {
        val updated = GroqCatalog.toggleLanguageFamily(
            current = _permState.value.selectedLanguages,
            family = family,
        )
        _permState.update { it.copy(selectedLanguages = updated) }
        viewModelScope.launch { repository.setSelectedLanguages(updated) }
    }

    fun onSelectFamilyScript(family: LanguageFamily, useRoman: Boolean) {
        val updated = GroqCatalog.selectFamilyScript(
            current = _permState.value.selectedLanguages,
            family = family,
            useRoman = useRoman,
        )
        _permState.update { it.copy(selectedLanguages = updated) }
        viewModelScope.launch { repository.setSelectedLanguages(updated) }
    }

    fun onContinueFromPermissions() {
        viewModelScope.launch {
            _effects.send(OnboardingEffect.ProceedToAutoPaste)
        }
    }

    fun onContinueFromAutoPaste() {
        viewModelScope.launch {
            _effects.send(OnboardingEffect.ProceedToLanguages)
        }
    }

    fun onFinishOnboarding() {
        viewModelScope.launch {
            repository.setSelectedLanguages(_permState.value.selectedLanguages)
            repository.setOnboardingCompleted(true)
            val perms = _permState.value.permissions
            if (perms.microphoneGranted && perms.overlayGranted) {
                repository.setBubbleEnabled(true)
            }
            _effects.send(OnboardingEffect.ProceedToHome)
        }
    }

    class Factory(
        private val repository: KoeRepository,
        private val cleanupProvider: CleanupProvider,
    ) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return OnboardingViewModel(repository, cleanupProvider) as T
        }
    }
}
