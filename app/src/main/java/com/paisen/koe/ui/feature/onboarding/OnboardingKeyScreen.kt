package com.paisen.koe.ui.feature.onboarding

import android.content.ClipboardManager
import android.content.Context
import androidx.browser.customtabs.CustomTabsIntent
import androidx.core.net.toUri
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.ArrowForward
import androidx.compose.material.icons.rounded.ContentPaste
import androidx.compose.material.icons.rounded.Key
import androidx.compose.material.icons.rounded.Visibility
import androidx.compose.material.icons.rounded.VisibilityOff
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.KoeLogoMark
import com.paisen.koe.ui.designsystem.LinearCard
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearMonoStyle
import com.paisen.koe.ui.designsystem.LinearPrimaryButton
import com.paisen.koe.ui.designsystem.LinearSecondaryButton
import com.paisen.koe.ui.designsystem.LinearTheme

private const val GROQ_KEYS_URL = "https://console.groq.com/keys"

/** User events emitted from OnboardingKeyScreen. */
sealed interface OnboardingKeyEvent {
    data class KeyChanged(val value: String) : OnboardingKeyEvent
    data object PasteClicked : OnboardingKeyEvent
    data object ClipboardChipClicked : OnboardingKeyEvent
    data object OpenGroqConsole : OnboardingKeyEvent
    data object ContinueClicked : OnboardingKeyEvent
}

/** Route wiring OnboardingViewModel to OnboardingKeyScreen with clipboard and Custom Tabs. */
@Composable
fun OnboardingKeyRoute(
    viewModel: OnboardingViewModel,
    onContinueToPermissions: () -> Unit,
) {
    val state by viewModel.keyState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onClipboardKeyDetected(readClipboardText(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.onClipboardKeyDetected(readClipboardText(context))
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            if (effect is OnboardingEffect.ProceedToPermissions) {
                onContinueToPermissions()
            }
        }
    }

    OnboardingKeyScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is OnboardingKeyEvent.KeyChanged -> viewModel.onKeyChanged(event.value)
                OnboardingKeyEvent.PasteClicked ->
                    readClipboardText(context)?.let(viewModel::onKeyChanged)
                OnboardingKeyEvent.ClipboardChipClicked -> viewModel.onApplyClipboardKey()
                OnboardingKeyEvent.OpenGroqConsole -> openGroqConsole(context)
                OnboardingKeyEvent.ContinueClicked -> viewModel.onVerifyAndContinue()
            }
        },
    )
}

/** Page 1 of onboarding: Groq API key entry, clipboard detection, and live verification gate. */
@Composable
fun OnboardingKeyScreen(
    state: OnboardingKeyUiState,
    onEvent: (OnboardingKeyEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var revealKey by rememberSaveable { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinearColors.Canvas)
            .statusBarsPadding()
            .navigationBarsPadding()
            .imePadding()
            .verticalScroll(rememberScrollState())
            .padding(Dimens.lg),
        verticalArrangement = Arrangement.spacedBy(Dimens.lg),
    ) {
        KeyHeaderSection()
        KeyInputCard(
            state = state,
            revealKey = revealKey,
            onToggleReveal = { revealKey = !revealKey },
            onEvent = onEvent,
        )
        GroqGuideCard(onOpenGroqConsole = { onEvent(OnboardingKeyEvent.OpenGroqConsole) })
        Spacer(modifier = Modifier.weight(1f, fill = true))
        VerifyContinueFooter(
            isVerifying = state.isVerifying,
            enabled = state.apiKeyInput.isNotBlank() && !state.isVerifying,
            onContinue = { onEvent(OnboardingKeyEvent.ContinueClicked) },
        )
    }
}

@Composable
private fun KeyHeaderSection(modifier: Modifier = Modifier) {
    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        KoeLogoMark(size = 36.dp)
        Spacer(modifier = Modifier.height(Dimens.xs))
        Text(
            text = "Step 1 of 2 · Groq Key",
            style = MaterialTheme.typography.labelMedium,
            color = LinearColors.PrimaryHover,
        )
        Text(
            text = "Connect your free Groq key",
            style = MaterialTheme.typography.headlineMedium,
            color = LinearColors.Ink,
        )
        Text(
            text = "Stored encrypted on device. Verified before continuing.",
            style = MaterialTheme.typography.bodyMedium,
            color = LinearColors.InkSubtle,
        )
    }
}

@Composable
private fun KeyInputCard(
    state: OnboardingKeyUiState,
    revealKey: Boolean,
    onToggleReveal: () -> Unit,
    onEvent: (OnboardingKeyEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier) {
        KeyTextField(
            value = state.apiKeyInput,
            revealKey = revealKey,
            onToggleReveal = onToggleReveal,
            onValueChange = { onEvent(OnboardingKeyEvent.KeyChanged(it)) },
        )
        Spacer(modifier = Modifier.height(Dimens.sm))
        KeyClipboardRow(
            clipboardKey = state.clipboardGroqKey,
            onPasteClick = { onEvent(OnboardingKeyEvent.PasteClicked) },
            onApplyClipboardChip = { onEvent(OnboardingKeyEvent.ClipboardChipClicked) },
        )
        if (!state.errorMessage.isNullOrBlank()) {
            Spacer(modifier = Modifier.height(Dimens.xs))
            Text(
                text = state.errorMessage,
                style = MaterialTheme.typography.bodySmall,
                color = LinearColors.Error,
            )
        }
    }
}

@Composable
private fun KeyTextField(
    value: String,
    revealKey: Boolean,
    onToggleReveal: () -> Unit,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        label = { Text("Groq API Key") },
        placeholder = { Text("gsk_...", style = LinearMonoStyle) },
        textStyle = LinearMonoStyle.copy(color = LinearColors.Ink),
        leadingIcon = {
            Icon(Icons.Rounded.Key, contentDescription = null, tint = LinearColors.InkSubtle)
        },
        trailingIcon = {
            IconButton(onClick = onToggleReveal) {
                Icon(
                    imageVector = if (revealKey) Icons.Rounded.VisibilityOff else Icons.Rounded.Visibility,
                    contentDescription = if (revealKey) "Hide key" else "Show key",
                    tint = LinearColors.InkSubtle,
                )
            }
        },
        visualTransformation = if (revealKey) VisualTransformation.None else PasswordVisualTransformation(),
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LinearColors.PrimaryFocus,
            unfocusedBorderColor = LinearColors.HairlineStrong,
            focusedContainerColor = LinearColors.Surface2,
            unfocusedContainerColor = LinearColors.Surface2,
            focusedTextColor = LinearColors.Ink,
            unfocusedTextColor = LinearColors.Ink,
            focusedLabelColor = LinearColors.InkMuted,
            unfocusedLabelColor = LinearColors.InkSubtle,
        ),
    )
}

@Composable
private fun KeyClipboardRow(
    clipboardKey: String?,
    onPasteClick: () -> Unit,
    onApplyClipboardChip: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        LinearSecondaryButton(text = "Paste", onClick = onPasteClick)
        if (clipboardKey != null) {
            Surface(
                modifier = Modifier
                    .heightIn(min = Dimens.touchTarget)
                    .clickable(onClick = onApplyClipboardChip),
                shape = RoundedCornerShape(Dimens.radiusMd),
                color = LinearColors.Surface2,
                border = BorderStroke(Dimens.hairline, LinearColors.Primary),
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xs),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                ) {
                    Icon(
                        imageVector = Icons.Rounded.ContentPaste,
                        contentDescription = null,
                        tint = LinearColors.PrimaryHover,
                        modifier = Modifier.size(16.dp),
                    )
                    Text(
                        text = "Paste copied key",
                        style = MaterialTheme.typography.bodySmall,
                        color = LinearColors.Ink,
                    )
                }
            }
        }
    }
}

@Composable
private fun GroqGuideCard(
    onOpenGroqConsole: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(
        modifier = modifier.clickable(onClick = onOpenGroqConsole),
        containerColor = LinearColors.Surface2,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "No key? Get a free Groq key",
                style = MaterialTheme.typography.titleMedium,
                color = LinearColors.PrimaryHover,
            )
            Icon(
                imageVector = Icons.AutoMirrored.Rounded.ArrowForward,
                contentDescription = "Open Groq Console",
                tint = LinearColors.PrimaryHover,
                modifier = Modifier.size(18.dp),
            )
        }
        Spacer(modifier = Modifier.height(Dimens.xs))
        Text(
            text = "1. Sign in  ·  2. Create key  ·  3. Paste here",
            style = MaterialTheme.typography.bodySmall,
            color = LinearColors.InkSubtle,
        )
    }
}

@Composable
private fun VerifyContinueFooter(
    isVerifying: Boolean,
    enabled: Boolean,
    onContinue: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        if (isVerifying) {
            CircularProgressIndicator(
                modifier = Modifier.size(20.dp),
                strokeWidth = 2.dp,
                color = LinearColors.PrimaryHover,
            )
        }
        LinearPrimaryButton(
            text = if (isVerifying) "Verifying..." else "Continue",
            onClick = onContinue,
            enabled = enabled,
            modifier = Modifier.fillMaxWidth(),
        )
    }
}

private fun readClipboardText(context: Context): String? {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
        ?: return null
    val clip = clipboard.primaryClip ?: return null
    if (clip.itemCount == 0) return null
    return clip.getItemAt(0).coerceToText(context)?.toString()?.trim()
}

private fun openGroqConsole(context: Context) {
    runCatching {
        CustomTabsIntent.Builder()
            .setShowTitle(true)
            .build()
            .launchUrl(context, GROQ_KEYS_URL.toUri())
    }
}

@Preview(showBackground = true)
@Composable
private fun OnboardingKeyScreenPreview() {
    LinearTheme {
        OnboardingKeyScreen(
            state = OnboardingKeyUiState(clipboardGroqKey = "gsk_demo1234567890123456"),
            onEvent = {},
        )
    }
}
