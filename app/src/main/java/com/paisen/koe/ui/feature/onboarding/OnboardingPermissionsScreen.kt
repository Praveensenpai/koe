package com.paisen.koe.ui.feature.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisen.koe.service.PermissionChecks
import com.paisen.koe.service.PermissionStatus
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearCard
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearPrimaryButton
import com.paisen.koe.ui.designsystem.LinearSecondaryButton
import com.paisen.koe.ui.designsystem.LinearTheme

/** User actions on Step 2 of onboarding (Microphone & Floating Bubble). */
sealed interface OnboardingPermissionsEvent {
    data object AllowMic : OnboardingPermissionsEvent
    data object AllowOverlay : OnboardingPermissionsEvent
    data object ContinueClicked : OnboardingPermissionsEvent
}

/** Route wiring OnboardingViewModel to OnboardingPermissionsScreen. */
@Composable
fun OnboardingPermissionsRoute(
    viewModel: OnboardingViewModel,
    onContinueToAutoPaste: () -> Unit,
) {
    val state by viewModel.permState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val micLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onPermissionsRefreshed(PermissionChecks.current(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onPermissionsRefreshed(PermissionChecks.current(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.onPermissionsRefreshed(PermissionChecks.current(context))
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            if (effect is OnboardingEffect.ProceedToAutoPaste) {
                onContinueToAutoPaste()
            }
        }
    }

    OnboardingPermissionsScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                OnboardingPermissionsEvent.AllowMic ->
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                OnboardingPermissionsEvent.AllowOverlay -> openOverlaySettings(context)
                OnboardingPermissionsEvent.ContinueClicked -> viewModel.onContinueFromPermissions()
            }
        },
    )
}

/** Step 2 of onboarding: Microphone and Floating Bubble permissions. */
@Composable
fun OnboardingPermissionsScreen(
    state: OnboardingPermissionsUiState,
    onEvent: (OnboardingPermissionsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val perms = state.permissions
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinearColors.Canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.lg),
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        PermissionsHeader()
        Spacer(modifier = Modifier.height(Dimens.xs))
        PermissionCard(
            icon = Icons.Rounded.Mic,
            title = "Microphone",
            subtitle = "Needed to hear and transcribe your voice.",
            granted = perms.microphoneGranted,
            onAction = { onEvent(OnboardingPermissionsEvent.AllowMic) },
        )
        PermissionCard(
            icon = Icons.Rounded.Layers,
            title = "Floating Bubble",
            subtitle = "Shows the voice orb whenever you tap a text box.",
            granted = perms.overlayGranted,
            onAction = { onEvent(OnboardingPermissionsEvent.AllowOverlay) },
        )
        Spacer(modifier = Modifier.weight(1f, fill = true))
        LinearPrimaryButton(
            text = "Continue",
            onClick = { onEvent(OnboardingPermissionsEvent.ContinueClicked) },
            enabled = state.canProceedFromPermissions,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun PermissionsHeader(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        Text(
            text = "Step 2 of 4 · Permissions",
            style = MaterialTheme.typography.labelMedium,
            color = LinearColors.PrimaryHover,
        )
        Text(
            text = "Allow mic and floating bubble",
            style = MaterialTheme.typography.headlineMedium,
            color = LinearColors.Ink,
        )
        Text(
            text = "Grant these two permissions so Koe can listen when you tap the orb.",
            style = MaterialTheme.typography.bodyMedium,
            color = LinearColors.InkSubtle,
        )
    }
}

@Composable
private fun PermissionCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(
        modifier = modifier,
        borderColor = if (granted) LinearColors.Success else LinearColors.Hairline,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            Icon(
                imageVector = icon,
                contentDescription = null,
                tint = if (granted) LinearColors.Success else LinearColors.PrimaryHover,
                modifier = Modifier.size(24.dp),
            )
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleMedium, color = LinearColors.Ink)
                Text(text = subtitle, style = MaterialTheme.typography.bodySmall, color = LinearColors.InkSubtle)
            }
            if (granted) {
                Icon(
                    imageVector = Icons.Rounded.CheckCircle,
                    contentDescription = "$title granted",
                    tint = LinearColors.Success,
                    modifier = Modifier.size(24.dp),
                )
            } else {
                LinearSecondaryButton(text = "Allow", onClick = onAction)
            }
        }
    }
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        "package:${context.packageName}".toUri(),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingPermissionsPreview() {
    LinearTheme {
        OnboardingPermissionsScreen(
            state = OnboardingPermissionsUiState(
                permissions = PermissionStatus(
                    microphoneGranted = true,
                    overlayGranted = false,
                    accessibilityEnabled = false,
                    notificationsGranted = true,
                ),
            ),
            onEvent = {},
        )
    }
}
