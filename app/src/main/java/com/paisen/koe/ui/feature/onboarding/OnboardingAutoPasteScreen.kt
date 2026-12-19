package com.paisen.koe.ui.feature.onboarding

import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AccessibilityNew
import androidx.compose.material.icons.rounded.CheckCircle
import androidx.compose.material.icons.rounded.Info
import androidx.compose.material.icons.rounded.MoreVert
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

/** User actions on Step 3 of onboarding (Auto Paste / Accessibility). */
sealed interface OnboardingAutoPasteEvent {
    data object OpenAccessibility : OnboardingAutoPasteEvent
    data object OpenAppInfo : OnboardingAutoPasteEvent
    data object ContinueClicked : OnboardingAutoPasteEvent
}

/** Route wiring OnboardingViewModel to OnboardingAutoPasteScreen. */
@Composable
fun OnboardingAutoPasteRoute(
    viewModel: OnboardingViewModel,
    onContinueToLanguages: () -> Unit,
) {
    val state by viewModel.permState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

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
            if (effect is OnboardingEffect.ProceedToLanguages) {
                onContinueToLanguages()
            }
        }
    }

    OnboardingAutoPasteScreen(
        enabled = state.permissions.accessibilityEnabled,
        isAndroid13Plus = Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU,
        onEvent = { event ->
            when (event) {
                OnboardingAutoPasteEvent.OpenAccessibility -> openAccessibilitySettings(context)
                OnboardingAutoPasteEvent.OpenAppInfo -> openAppInfoSettings(context)
                OnboardingAutoPasteEvent.ContinueClicked -> viewModel.onContinueFromAutoPaste()
            }
        },
    )
}

/** Step 3 of onboarding: Auto Paste setup with step-by-step Android restricted-setting guide. */
@Composable
fun OnboardingAutoPasteScreen(
    enabled: Boolean,
    isAndroid13Plus: Boolean,
    onEvent: (OnboardingAutoPasteEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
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
        AutoPasteHeader()
        AutoPasteStatusCard(enabled = enabled)
        if (!enabled) {
            if (isAndroid13Plus) {
                RestrictedGuideCard(onEvent = onEvent)
            } else {
                SimpleGuideCard(onOpenAccessibility = { onEvent(OnboardingAutoPasteEvent.OpenAccessibility) })
            }
        }
        Spacer(modifier = Modifier.weight(1f, fill = true))
        LinearPrimaryButton(
            text = "Continue",
            onClick = { onEvent(OnboardingAutoPasteEvent.ContinueClicked) },
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun AutoPasteHeader(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        Text(
            text = "Step 3 of 4 · Auto Paste",
            style = MaterialTheme.typography.labelMedium,
            color = LinearColors.PrimaryHover,
        )
        Text(
            text = "Enable Auto Paste",
            style = MaterialTheme.typography.headlineMedium,
            color = LinearColors.Ink,
        )
        Text(
            text = "Lets Koe type your cleaned voice text directly at your cursor in any app.",
            style = MaterialTheme.typography.bodyMedium,
            color = LinearColors.InkSubtle,
        )
    }
}

@Composable
private fun AutoPasteStatusCard(
    enabled: Boolean,
    modifier: Modifier = Modifier,
) {
    LinearCard(
        modifier = modifier,
        borderColor = if (enabled) LinearColors.Success else LinearColors.Hairline,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        ) {
            Icon(
                imageVector = if (enabled) Icons.Rounded.CheckCircle else Icons.Rounded.AccessibilityNew,
                contentDescription = null,
                tint = if (enabled) LinearColors.Success else LinearColors.PrimaryHover,
                modifier = Modifier.size(26.dp),
            )
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = if (enabled) "Auto Paste is turned on" else "Not turned on yet",
                    style = MaterialTheme.typography.titleMedium,
                    color = LinearColors.Ink,
                )
                Text(
                    text = if (enabled) "You are ready to continue." else "Follow the steps below to unlock it.",
                    style = MaterialTheme.typography.bodySmall,
                    color = LinearColors.InkSubtle,
                )
            }
        }
    }
}

@Composable
private fun RestrictedGuideCard(
    onEvent: (OnboardingAutoPasteEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier, containerColor = LinearColors.Surface2) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Icon(
                imageVector = Icons.Rounded.Info,
                contentDescription = null,
                tint = LinearColors.PrimaryHover,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "If Android says \"Restricted setting\"",
                style = MaterialTheme.typography.titleSmall,
                color = LinearColors.Ink,
            )
        }
        Spacer(modifier = Modifier.height(Dimens.sm))
        StepInstructionRow(
            number = "1",
            title = "Try turning on Koe first",
            detail = "Tap Open Accessibility, select Koe (under Downloaded apps), and try turning it on. Android only shows the unlock option after this.",
        )
        Spacer(modifier = Modifier.height(Dimens.sm))
        StepInstructionRow(
            number = "2",
            title = "Dismiss the warning",
            detail = "If you see \"Restricted setting — for your security\", tap OK and come back to Koe.",
        )
        Spacer(modifier = Modifier.height(Dimens.sm))
        StepInstructionRow(
            number = "3",
            title = "Unlock in App Info",
            detail = "Tap Open App Info below, tap the three dots in the top-right corner, choose Allow restricted settings, and confirm your PIN or fingerprint.",
            showMenuHint = true,
        )
        Spacer(modifier = Modifier.height(Dimens.sm))
        StepInstructionRow(
            number = "4",
            title = "Turn on Auto Paste",
            detail = "Tap Open Accessibility again, choose Koe, and switch on Use Koe.",
        )
        Spacer(modifier = Modifier.height(Dimens.md))
        GuideActionButtons(onEvent = onEvent)
    }
}

@Composable
private fun GuideActionButtons(
    onEvent: (OnboardingAutoPasteEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        LinearSecondaryButton(
            text = "Open Accessibility",
            onClick = { onEvent(OnboardingAutoPasteEvent.OpenAccessibility) },
            modifier = Modifier.fillMaxWidth(),
        )
        LinearSecondaryButton(
            text = "Open App Info (3-dot unlock)",
            onClick = { onEvent(OnboardingAutoPasteEvent.OpenAppInfo) },
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun SimpleGuideCard(
    onOpenAccessibility: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier, containerColor = LinearColors.Surface2) {
        StepInstructionRow(
            number = "1",
            title = "Open Accessibility settings",
            detail = "Tap the button below and select Koe from the list.",
        )
        Spacer(modifier = Modifier.height(Dimens.sm))
        StepInstructionRow(
            number = "2",
            title = "Turn on Use Koe",
            detail = "Confirm the prompt, then return here to continue.",
        )
        Spacer(modifier = Modifier.height(Dimens.md))
        LinearSecondaryButton(
            text = "Open Accessibility",
            onClick = onOpenAccessibility,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

@Composable
private fun StepInstructionRow(
    number: String,
    title: String,
    detail: String,
    modifier: Modifier = Modifier,
    showMenuHint: Boolean = false,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        verticalAlignment = Alignment.Top,
    ) {
        Surface(
            modifier = Modifier.size(24.dp),
            shape = CircleShape,
            color = LinearColors.Primary,
        ) {
            Box(contentAlignment = Alignment.Center) {
                Text(
                    text = number,
                    style = MaterialTheme.typography.labelSmall,
                    color = LinearColors.OnPrimary,
                )
            }
        }
        Column(
            modifier = Modifier.weight(1f),
            verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.xxs),
            ) {
                Text(text = title, style = MaterialTheme.typography.titleSmall, color = LinearColors.Ink)
                if (showMenuHint) {
                    Icon(
                        imageVector = Icons.Rounded.MoreVert,
                        contentDescription = "Three-dot menu",
                        tint = LinearColors.PrimaryHover,
                        modifier = Modifier.size(16.dp),
                    )
                }
            }
            Text(text = detail, style = MaterialTheme.typography.bodySmall, color = LinearColors.InkSubtle)
        }
    }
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
private fun OnboardingAutoPastePreview() {
    LinearTheme {
        OnboardingAutoPasteScreen(
            enabled = PermissionStatus(true, true, false, true).accessibilityEnabled,
            isAndroid13Plus = true,
            onEvent = {},
        )
    }
}
