package com.paisen.koe.ui.feature.splash

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.KoeLogoMark
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearTheme

/** Route wiring SplashViewModel to SplashScreen. */
@Composable
fun SplashRoute(
    viewModel: SplashViewModel,
    onNavigateToKey: () -> Unit,
    onNavigateToPermissions: () -> Unit,
    onNavigateToHome: () -> Unit,
) {
    val destination by viewModel.destination.collectAsStateWithLifecycle()

    LaunchedEffect(destination) {
        when (destination) {
            SplashDestination.ONBOARDING_KEY -> onNavigateToKey()
            SplashDestination.ONBOARDING_PERMISSIONS -> onNavigateToPermissions()
            SplashDestination.HOME -> onNavigateToHome()
            SplashDestination.PENDING -> Unit
        }
    }

    SplashScreen()
}

/** Minimal dark splash canvas displaying Koe's waveform mark. */
@Composable
fun SplashScreen(modifier: Modifier = Modifier) {
    Box(
        modifier = modifier
            .fillMaxSize()
            .background(LinearColors.Canvas),
        contentAlignment = Alignment.Center,
    ) {
        Column(
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            KoeLogoMark(size = 56.dp)
            Text(
                text = "Koe",
                style = MaterialTheme.typography.headlineMedium,
                color = LinearColors.Ink,
            )
            Text(
                text = "Voice to clean text, anywhere",
                style = MaterialTheme.typography.bodySmall,
                color = LinearColors.InkSubtle,
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun SplashScreenPreview() {
    LinearTheme {
        SplashScreen()
    }
}
