package com.paisen.koe

import android.graphics.Color
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.lifecycleScope
import com.paisen.koe.service.KoeForegroundService
import com.paisen.koe.service.PermissionChecks
import com.paisen.koe.ui.designsystem.LinearTheme
import com.paisen.koe.ui.feature.history.HistoryViewModel
import com.paisen.koe.ui.feature.home.HomeViewModel
import com.paisen.koe.ui.feature.library.LibraryViewModel
import com.paisen.koe.ui.feature.onboarding.OnboardingViewModel
import com.paisen.koe.ui.feature.settings.SettingsViewModel
import com.paisen.koe.ui.feature.splash.SplashViewModel
import com.paisen.koe.ui.navigation.KoeNavHost
import com.paisen.koe.ui.navigation.KoeViewModels
import kotlinx.coroutines.launch

/** Main companion activity hosting Koe's Compose navigation graph. */
class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge(
            statusBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
            navigationBarStyle = SystemBarStyle.dark(Color.TRANSPARENT),
        )
        val container = (application as KoeApplication).container
        val viewModels = createViewModels(container)
        setContent {
            LinearTheme {
                KoeNavHost(viewModels = viewModels)
            }
        }
    }

    override fun onResume() {
        super.onResume()
        val container = (application as KoeApplication).container
        lifecycleScope.launch {
            val settings = container.repository.currentSettings()
            val perms = PermissionChecks.current(this@MainActivity)
            if (settings.bubbleEnabled && perms.microphoneGranted && perms.overlayGranted) {
                KoeForegroundService.start(this@MainActivity)
            }
        }
    }

    private fun createViewModels(container: com.paisen.koe.di.AppContainer): KoeViewModels {
        val splash = ViewModelProvider(
            this,
            SplashViewModel.Factory(container.repository),
        )[SplashViewModel::class.java]
        val onboarding = ViewModelProvider(
            this,
            OnboardingViewModel.Factory(container.repository, container.groqClient),
        )[OnboardingViewModel::class.java]
        val home = ViewModelProvider(
            this,
            HomeViewModel.Factory(
                container.repository,
                container.audioCaptureManager,
                container.dictationPipeline,
            ),
        )[HomeViewModel::class.java]
        val library = ViewModelProvider(
            this,
            LibraryViewModel.Factory(container.repository),
        )[LibraryViewModel::class.java]
        val history = ViewModelProvider(
            this,
            HistoryViewModel.Factory(container.repository, container.dictationPipeline),
        )[HistoryViewModel::class.java]
        val settings = ViewModelProvider(
            this,
            SettingsViewModel.Factory(container.repository, container.groqClient),
        )[SettingsViewModel::class.java]
        return KoeViewModels(splash, onboarding, home, library, history, settings)
    }
}
