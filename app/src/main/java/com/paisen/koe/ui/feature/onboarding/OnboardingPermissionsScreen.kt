package com.paisen.koe.ui.feature.onboarding

import android.Manifest
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Layers
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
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
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.service.KoeForegroundService
import com.paisen.koe.service.PermissionChecks
import com.paisen.koe.service.PermissionStatus
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearCard
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearPrimaryButton
import com.paisen.koe.ui.designsystem.LinearSecondaryButton
import com.paisen.koe.ui.designsystem.LinearTheme
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf

/** User actions on the 3-tap permissions & language onboarding screen. */
sealed interface OnboardingPermissionsEvent {
    data object AllowMic : OnboardingPermissionsEvent
    data object AllowOverlay : OnboardingPermissionsEvent
    data object EnableAccessibility : OnboardingPermissionsEvent
    data object OpenAppInfo : OnboardingPermissionsEvent
    data class ToggleLanguage(val code: String) : OnboardingPermissionsEvent
    data object StartKoe : OnboardingPermissionsEvent
}

/** Route wiring OnboardingViewModel to OnboardingPermissionsScreen. */
@Composable
fun OnboardingPermissionsRoute(
    viewModel: OnboardingViewModel,
    onCompleted: () -> Unit,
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
            if (effect is OnboardingEffect.ProceedToHome) {
                val perms = PermissionChecks.current(context)
                if (perms.microphoneGranted && perms.overlayGranted) {
                    KoeForegroundService.start(context)
                }
                onCompleted()
            }
        }
    }

    OnboardingPermissionsScreen(
        state = state,
        isAndroid13Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        onEvent = { event ->
            when (event) {
                OnboardingPermissionsEvent.AllowMic ->
                    micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                OnboardingPermissionsEvent.AllowOverlay -> openOverlaySettings(context)
                OnboardingPermissionsEvent.EnableAccessibility -> openAccessibilitySettings(context)
                OnboardingPermissionsEvent.OpenAppInfo -> openAppInfoSettings(context)
                is OnboardingPermissionsEvent.ToggleLanguage -> viewModel.onToggleLanguage(event.code)
                OnboardingPermissionsEvent.StartKoe -> viewModel.onFinishOnboarding()
            }
        },
    )
}

/** Page 2 of onboarding: 3-tap permissions and initial language/script selection. */
@Composable
fun OnboardingPermissionsScreen(
    state: OnboardingPermissionsUiState,
    isAndroid13Plus: Boolean,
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
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.lg),
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        PermissionsHeader()
        PermissionRowCard(
            icon = Icons.Rounded.Mic,
            title = "Microphone",
            subtitle = "Record your voice",
            granted = perms.microphoneGranted,
            onAction = { onEvent(OnboardingPermissionsEvent.AllowMic) },
        )
        PermissionRowCard(
            icon = Icons.Rounded.Layers,
            title = "Floating Bubble",
            subtitle = "Show mic over any app",
            granted = perms.overlayGranted,
            onAction = { onEvent(OnboardingPermissionsEvent.AllowOverlay) },
        )
        PermissionRowCard(
            icon = Icons.Rounded.AccessibilityNew,
            title = "Auto Paste",
            subtitle = "Insert text at cursor",
            granted = perms.accessibilityEnabled,
            onAction = { onEvent(OnboardingPermissionsEvent.EnableAccessibility) },
        )
        if (isAndroid13Plus && !perms.accessibilityEnabled) {
            RestrictedSettingsTipCard(
                onOpenAppInfo = { onEvent(OnboardingPermissionsEvent.OpenAppInfo) },
            )
        }
        OnboardingLanguageCard(
            selectedCodes = state.selectedLanguages,
            onToggle = { onEvent(OnboardingPermissionsEvent.ToggleLanguage(it)) },
        )
        Spacer(modifier = Modifier.weight(1f, fill = true))
        LinearPrimaryButton(
            text = "Start Using Koe",
            onClick = { onEvent(OnboardingPermissionsEvent.StartKoe) },
            enabled = state.canStart,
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
            text = "Step 2 of 2 · Setup",
            style = MaterialTheme.typography.labelMedium,
            color = LinearColors.PrimaryHover,
        )
        Text(
            text = "3-tap setup",
            style = MaterialTheme.typography.headlineMedium,
            color = LinearColors.Ink,
        )
        Text(
            text = "Enable permissions and pick your preferred output script.",
            style = MaterialTheme.typography.bodyMedium,
            color = LinearColors.InkSubtle,
        )
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun OnboardingLanguageCard(
    selectedCodes: ImmutableSet<String>,
    onToggle: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Icon(Icons.Rounded.Language, contentDescription = null, tint = LinearColors.PrimaryHover, modifier = Modifier.size(18.dp))
            Text("Languages & Scripts (Multi-select)", style = MaterialTheme.typography.titleMedium, color = LinearColors.Ink)
        }
        Spacer(modifier = Modifier.height(Dimens.xxs))
        Text(
            text = "Pick multiple (e.g. Auto + Kanglish + Hinglish for Roman letters).",
            style = MaterialTheme.typography.bodySmall,
            color = LinearColors.InkSubtle,
        )
        Spacer(modifier = Modifier.height(Dimens.sm))
        FlowRow(
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
            verticalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            GroqCatalog.quickLanguageCodes.forEach { code ->
                val selected = code in selectedCodes
                Surface(
                    modifier = Modifier.clickable { onToggle(code) },
                    shape = RoundedCornerShape(999.dp),
                    color = if (selected) LinearColors.Surface2 else LinearColors.Canvas,
                    border = BorderStroke(
                        Dimens.hairline,
                        if (selected) LinearColors.Primary else LinearColors.Hairline,
                    ),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xs),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.xxs),
                    ) {
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = null,
                                tint = LinearColors.PrimaryHover,
                                modifier = Modifier.size(14.dp),
                            )
                        }
                        Text(
                            text = GroqCatalog.languageShortLabel(code),
                            style = MaterialTheme.typography.bodySmall,
                            color = if (selected) LinearColors.Ink else LinearColors.InkSubtle,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun PermissionRowCard(
    icon: ImageVector,
    title: String,
    subtitle: String,
    granted: Boolean,
    onAction: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val actionLabel = if (title == "Auto Paste") "Enable" else "Allow"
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
                modifier = Modifier.size(22.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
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
                LinearSecondaryButton(text = actionLabel, onClick = onAction)
            }
        }
    }
}

@Composable
private fun RestrictedSettingsTipCard(
    onOpenAppInfo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier, containerColor = LinearColors.Surface2) {
        Text(
            text = "Sideloaded APK? Tap App Info -> More -> Allow restricted settings",
            style = MaterialTheme.typography.bodySmall,
            color = LinearColors.InkMuted,
        )
        Spacer(modifier = Modifier.height(Dimens.xs))
        LinearSecondaryButton(text = "Open App Info", onClick = onOpenAppInfo)
    }
}

private fun openOverlaySettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
        "package:${context.packageName}".toUri(),
    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun openAccessibilitySettings(context: Context) {
    val intent = Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

private fun openAppInfoSettings(context: Context) {
    val intent = Intent(
        Settings.ACTION_APPLICATION_DETAILS_SETTINGS,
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
                permissions = PermissionStatus(true, true, false, true),
                selectedLanguages = persistentSetOf("auto", "kanglish"),
            ),
            isAndroid13Plus = true,
            onEvent = {},
        )
    }
}
