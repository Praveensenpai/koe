package com.paisen.koe.ui.feature.splash

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.paisen.koe.data.repository.KoeRepository
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Destination resolved by SplashScreen once initial state loads. */
enum class SplashDestination {
    PENDING,
    ONBOARDING_KEY,
    ONBOARDING_PERMISSIONS,
    HOME,
}

/** Resolves initial navigation target based on saved Groq key and onboarding state. */
class SplashViewModel(
    private val repository: KoeRepository,
) : ViewModel() {

    private val _destination = MutableStateFlow(SplashDestination.PENDING)
    val destination: StateFlow<SplashDestination> = _destination.asStateFlow()

    init {
        viewModelScope.launch {
            repository.ensureBuiltInStylesSeeded()
            val settings = repository.currentSettings()
            val hasKey = !repository.getApiKey().isNullOrBlank()
            delay(380L)
            _destination.value = when {
                !hasKey -> SplashDestination.ONBOARDING_KEY
                !settings.onboardingCompleted -> SplashDestination.ONBOARDING_PERMISSIONS
                else -> SplashDestination.HOME
            }
        }
    }

    class Factory(private val repository: KoeRepository) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T {
            return SplashViewModel(repository) as T
        }
    }
}
