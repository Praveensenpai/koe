package com.paisen.koe.ui.feature.home

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Build
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.core.net.toUri
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleEventObserver
import androidx.lifecycle.compose.LocalLifecycleOwner
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.model.HomeStats
import com.paisen.koe.service.KoeForegroundService
import com.paisen.koe.service.PermissionChecks
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearCard
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearTheme
import com.paisen.koe.ui.feature.settings.MultiLanguagePickerDialog
import kotlinx.collections.immutable.persistentListOf

/** Events emitted by HomeScreen. */
sealed interface HomeEvent {
    data class ToggleBubble(val enabled: Boolean) : HomeEvent
    data class SelectStyle(val styleId: String) : HomeEvent
    data class ToggleLanguage(val code: String) : HomeEvent
    data class SandboxTextChanged(val text: String) : HomeEvent
    data object ToggleSandboxMic : HomeEvent
    data class CopyRecent(val text: String) : HomeEvent
}

/** Route connecting HomeViewModel, permissions, foreground service, and HomeScreen. */
@Composable
fun HomeRoute(
    viewModel: HomeViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    val lifecycleOwner = LocalLifecycleOwner.current

    val micLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onPermissionsUpdated(PermissionChecks.current(context))
    }
    val notifyLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission(),
    ) {
        viewModel.onPermissionsUpdated(PermissionChecks.current(context))
    }

    DisposableEffect(lifecycleOwner, context) {
        val observer = LifecycleEventObserver { _, event ->
            if (event == Lifecycle.Event.ON_RESUME) {
                viewModel.onPermissionsUpdated(PermissionChecks.current(context))
            }
        }
        lifecycleOwner.lifecycle.addObserver(observer)
        viewModel.onPermissionsUpdated(PermissionChecks.current(context))
        onDispose { lifecycleOwner.lifecycle.removeObserver(observer) }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HomeEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.text)
                is HomeEffect.CopyText -> copyToClipboard(context, effect.text)
                HomeEffect.RequestMicPermission -> micLauncher.launch(Manifest.permission.RECORD_AUDIO)
                HomeEffect.RequestOverlayPermission -> {
                    val intent = Intent(
                        Settings.ACTION_MANAGE_OVERLAY_PERMISSION,
                        "package:${context.packageName}".toUri(),
                    ).addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
                    runCatching { context.startActivity(intent) }
                }
                HomeEffect.RequestNotificationPermission -> {
                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                        notifyLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                    }
                }
                HomeEffect.StartBubbleService -> KoeForegroundService.start(context)
                HomeEffect.StopBubbleService -> KoeForegroundService.stop(context)
            }
        }
    }

    HomeScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is HomeEvent.ToggleBubble -> viewModel.onToggleBubble(event.enabled)
                is HomeEvent.SelectStyle -> viewModel.onSelectStyle(event.styleId)
                is HomeEvent.ToggleLanguage -> viewModel.onToggleLanguage(event.code)
                is HomeEvent.SandboxTextChanged -> viewModel.onSandboxTextChanged(event.text)
                HomeEvent.ToggleSandboxMic -> viewModel.onToggleSandboxRecording()
                is HomeEvent.CopyRecent -> viewModel.onCopyRecent(event.text)
            }
        },
    )
}

/** Stateless Home dashboard featuring bubble master control, metrics, sandbox, and recent items. */
@Composable
fun HomeScreen(
    state: HomeUiState,
    onEvent: (HomeEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var showLanguagePicker by remember { mutableStateOf(false) }

    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LinearColors.Canvas),
        contentPadding = PaddingValues(Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        item(key = "bubble_master", contentType = "master") {
            BubbleMasterCard(
                enabled = state.bubbleEnabled,
                activeStyleName = state.activeStyle.name,
                selectedLanguages = state.selectedLanguages,
                onToggle = { onEvent(HomeEvent.ToggleBubble(it)) },
                onPickLanguage = { showLanguagePicker = true },
            )
        }
        item(key = "style_strip", contentType = "styles") {
            StylePillRow(
                styles = state.availableStyles,
                activeStyleId = state.activeStyle.id,
                onSelect = { onEvent(HomeEvent.SelectStyle(it)) },
            )
        }
        item(key = "stats_row", contentType = "stats") {
            StatsSummaryRow(stats = state.stats)
        }
        item(key = "sandbox_card", contentType = "sandbox") {
            DictationSandboxCard(
                state = state,
                onTextChanged = { onEvent(HomeEvent.SandboxTextChanged(it)) },
                onToggleMic = { onEvent(HomeEvent.ToggleSandboxMic) },
            )
        }
        item(key = "recent_header", contentType = "header") {
            Text(
                text = "RECENT ACTIVITY",
                style = MaterialTheme.typography.labelMedium,
                color = LinearColors.InkSubtle,
                modifier = Modifier.padding(top = Dimens.xs),
            )
        }
        if (state.recentDictations.isEmpty()) {
            item(key = "recent_empty", contentType = "empty") {
                LinearCard(containerColor = LinearColors.Surface1) {
                    Text(
                        text = "No dictations yet. Tap the sandbox mic or turn on Floating Bubble.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LinearColors.InkSubtle,
                    )
                }
            }
        } else {
            items(
                items = state.recentDictations,
                key = { it.id },
                contentType = { "recent_item" },
            ) { entry ->
                RecentDictationRow(
                    entry = entry,
                    onCopy = { onEvent(HomeEvent.CopyRecent(entry.finalText)) },
                )
            }
        }
    }

    if (showLanguagePicker) {
        MultiLanguagePickerDialog(
            selectedLanguages = state.selectedLanguages,
            onDismiss = { showLanguagePicker = false },
            onToggleLanguage = { onEvent(HomeEvent.ToggleLanguage(it)) },
        )
    }
}

private fun copyToClipboard(context: Context, text: String) {
    val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager ?: return
    clipboard.setPrimaryClip(ClipData.newPlainText("Koe", text))
}

@Preview(showBackground = true)
@Composable
private fun HomeScreenPreview() {
    LinearTheme {
        HomeScreen(
            state = HomeUiState(
                bubbleEnabled = true,
                stats = HomeStats(totalWords = 412, timeSavedSeconds = 432, avgLatencyMs = 680),
                recentDictations = persistentListOf(
                    DictationEntry(
                        id = 1L,
                        rawText = "um meet at five actually six",
                        cleanedText = "meet at five actually six",
                        finalText = "Meet at 6.",
                        appPackage = "com.whatsapp",
                        appLabel = "WhatsApp",
                        styleId = "casual",
                        styleName = "Casual",
                        sttMs = 380,
                        llmMs = 240,
                        wordCount = 3,
                        isCommandMode = false,
                        createdAtEpochMs = 1L,
                    ),
                ),
            ),
            onEvent = {},
        )
    }
}
