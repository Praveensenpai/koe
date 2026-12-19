package com.paisen.koe.ui.feature.settings

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ChevronRight
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisen.koe.domain.model.AudioFormat
import com.paisen.koe.domain.model.BubbleVisibilityMode
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearCard
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearMonoStyle
import com.paisen.koe.ui.designsystem.LinearSecondaryButton
import com.paisen.koe.ui.designsystem.LinearTheme

/** User actions emitted from SettingsScreen. */
sealed interface SettingsEvent {
    data object ReverifyKey : SettingsEvent
    data class SaveNewKey(val key: String) : SettingsEvent
    data object ClearKeyError : SettingsEvent
    data class SelectSttModel(val model: String) : SettingsEvent
    data class SelectCleanupModel(val model: String) : SettingsEvent
    data class ToggleLanguage(val code: String) : SettingsEvent
    data class SelectAudioFormat(val format: AudioFormat) : SettingsEvent
    data class SelectBubbleVisibility(val mode: BubbleVisibilityMode) : SettingsEvent
    data class ToggleShrinkWhenIdle(val enabled: Boolean) : SettingsEvent
    data class ToggleEdgeSnap(val enabled: Boolean) : SettingsEvent
    data class ToggleHaptics(val enabled: Boolean) : SettingsEvent
    data object OpenBatterySettings : SettingsEvent
    data object ExportJson : SettingsEvent
    data object ImportJson : SettingsEvent
}

/** Route connecting SettingsViewModel, SAF export/import launchers, and SettingsScreen. */
@Composable
fun SettingsRoute(
    viewModel: SettingsViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current
    var pendingExportJson by remember { mutableStateOf<String?>(null) }
    var dialogState by remember { mutableStateOf<SettingsDialogState>(SettingsDialogState.Closed) }

    val exportLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.CreateDocument("application/json"),
    ) { uri: Uri? ->
        val payload = pendingExportJson
        pendingExportJson = null
        if (uri != null && payload != null) {
            runCatching {
                context.contentResolver.openOutputStream(uri)?.use { out ->
                    out.write(payload.toByteArray(Charsets.UTF_8))
                }
            }
        }
    }

    val importLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            val content = runCatching {
                context.contentResolver.openInputStream(uri)?.bufferedReader()?.use { it.readText() }
            }.getOrNull()
            if (content != null) viewModel.importLibrary(content)
        }
    }

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is SettingsEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
                is SettingsEffect.ExportJsonReady -> {
                    pendingExportJson = effect.json
                    exportLauncher.launch(effect.fileName)
                }
                SettingsEffect.CloseKeyDialog -> dialogState = SettingsDialogState.Closed
            }
        }
    }

    SettingsScreen(
        state = state,
        dialogState = dialogState,
        onDialogChange = { dialogState = it },
        onEvent = { event ->
            when (event) {
                SettingsEvent.ReverifyKey -> viewModel.onReverifyCurrentKey()
                is SettingsEvent.SaveNewKey -> viewModel.onVerifyAndSaveKey(event.key)
                SettingsEvent.ClearKeyError -> viewModel.onClearKeyError()
                is SettingsEvent.SelectSttModel -> viewModel.setSttModel(event.model)
                is SettingsEvent.SelectCleanupModel -> viewModel.setCleanupModel(event.model)
                is SettingsEvent.ToggleLanguage -> viewModel.toggleLanguage(event.code)
                is SettingsEvent.SelectAudioFormat -> viewModel.setAudioFormat(event.format)
                is SettingsEvent.SelectBubbleVisibility -> viewModel.setBubbleVisibilityMode(event.mode)
                is SettingsEvent.ToggleShrinkWhenIdle -> viewModel.setBubbleShrinkWhenIdle(event.enabled)
                is SettingsEvent.ToggleEdgeSnap -> viewModel.setBubbleEdgeSnap(event.enabled)
                is SettingsEvent.ToggleHaptics -> viewModel.setHapticsEnabled(event.enabled)
                SettingsEvent.OpenBatterySettings -> openBatterySettings(context)
                SettingsEvent.ExportJson -> viewModel.exportLibrary()
                SettingsEvent.ImportJson -> importLauncher.launch(arrayOf("application/json"))
            }
        },
    )
}

/** Stateless Settings screen for Groq models, audio format, bubble behavior, and JSON backup. */
@Composable
fun SettingsScreen(
    state: SettingsUiState,
    dialogState: SettingsDialogState,
    onDialogChange: (SettingsDialogState) -> Unit,
    onEvent: (SettingsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    LazyColumn(
        modifier = modifier
            .fillMaxSize()
            .background(LinearColors.Canvas),
        contentPadding = PaddingValues(Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        item(key = "title") {
            Text("Settings", style = MaterialTheme.typography.headlineMedium, color = LinearColors.Ink)
        }
        item(key = "api_key_card") {
            GroqKeyCard(
                maskedKey = state.maskedApiKey,
                isVerifying = state.isVerifyingKey,
                onReverify = { onEvent(SettingsEvent.ReverifyKey) },
                onChangeKey = {
                    onEvent(SettingsEvent.ClearKeyError)
                    onDialogChange(SettingsDialogState.EditApiKey)
                },
            )
        }
        item(key = "models_card") {
            ModelsAudioCard(
                state = state,
                onDialogChange = onDialogChange,
                onToggleAudioFormat = {
                    val next = if (settings.audioFormat == AudioFormat.WAV) AudioFormat.M4A else AudioFormat.WAV
                    onEvent(SettingsEvent.SelectAudioFormat(next))
                },
            )
        }
        item(key = "bubble_card") {
            BubbleBehaviorCard(state = state, onEvent = onEvent)
        }
        item(key = "backup_card") {
            BackupCard(
                onExport = { onEvent(SettingsEvent.ExportJson) },
                onImport = { onEvent(SettingsEvent.ImportJson) },
            )
        }
    }

    SettingsDialogHost(
        dialogState = dialogState,
        state = state,
        onDismiss = { onDialogChange(SettingsDialogState.Closed) },
        onEvent = onEvent,
    )
}

@Composable
private fun GroqKeyCard(
    maskedKey: String,
    isVerifying: Boolean,
    onReverify: () -> Unit,
    onChangeKey: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier) {
        Text("GROQ API KEY", style = MaterialTheme.typography.labelMedium, color = LinearColors.InkSubtle)
        Spacer(modifier = Modifier.height(Dimens.xs))
        Text(text = maskedKey, style = LinearMonoStyle, color = LinearColors.Ink)
        Spacer(modifier = Modifier.height(Dimens.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.xs)) {
            LinearSecondaryButton(
                text = if (isVerifying) "Checking..." else "Re-verify",
                enabled = !isVerifying,
                onClick = onReverify,
            )
            LinearSecondaryButton(text = "Change Key", onClick = onChangeKey)
        }
    }
}

@Composable
private fun ModelsAudioCard(
    state: SettingsUiState,
    onDialogChange: (SettingsDialogState) -> Unit,
    onToggleAudioFormat: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    val langLabel = GroqCatalog.formatLanguageList(settings.selectedLanguages)
    LinearCard(modifier = modifier) {
        Text("MODELS & AUDIO", style = MaterialTheme.typography.labelMedium, color = LinearColors.InkSubtle)
        Spacer(modifier = Modifier.height(Dimens.xs))
        SettingsNavRow("STT Model", settings.sttModel, onClick = {
            onDialogChange(SettingsDialogState.PickSttModel)
        })
        HorizontalDivider(color = LinearColors.Hairline)
        SettingsNavRow("Cleanup Model", settings.cleanupModel, onClick = {
            onDialogChange(SettingsDialogState.PickCleanupModel)
        })
        HorizontalDivider(color = LinearColors.Hairline)
        SettingsNavRow("Language", langLabel, onClick = {
            onDialogChange(SettingsDialogState.PickLanguage)
        })
        HorizontalDivider(color = LinearColors.Hairline)
        SettingsNavRow("Audio Format", settings.audioFormat.label, onClick = onToggleAudioFormat)
    }
}

@Composable
private fun BubbleBehaviorCard(
    state: SettingsUiState,
    onEvent: (SettingsEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val settings = state.settings
    val nextMode = if (settings.bubbleVisibilityMode == BubbleVisibilityMode.ONLY_WHEN_TYPING) {
        BubbleVisibilityMode.ALWAYS_DOCKED
    } else {
        BubbleVisibilityMode.ONLY_WHEN_TYPING
    }
    LinearCard(modifier = modifier) {
        Text("BUBBLE & SYSTEM", style = MaterialTheme.typography.labelMedium, color = LinearColors.InkSubtle)
        Spacer(modifier = Modifier.height(Dimens.xs))
        SettingsNavRow("Visibility", settings.bubbleVisibilityMode.label, onClick = {
            onEvent(SettingsEvent.SelectBubbleVisibility(nextMode))
        })
        HorizontalDivider(color = LinearColors.Hairline)
        SettingsSwitchRow(
            title = "Shrink When Idle",
            checked = settings.bubbleShrinkWhenIdle,
            onCheckedChange = { onEvent(SettingsEvent.ToggleShrinkWhenIdle(it)) },
        )
        HorizontalDivider(color = LinearColors.Hairline)
        SettingsSwitchRow(
            title = "Edge Snap",
            checked = settings.bubbleEdgeSnap,
            onCheckedChange = { onEvent(SettingsEvent.ToggleEdgeSnap(it)) },
        )
        HorizontalDivider(color = LinearColors.Hairline)
        SettingsSwitchRow(
            title = "Haptic Feedback",
            checked = settings.hapticsEnabled,
            onCheckedChange = { onEvent(SettingsEvent.ToggleHaptics(it)) },
        )
        HorizontalDivider(color = LinearColors.Hairline)
        SettingsNavRow("Keep Alive", "Battery optimization settings", onClick = {
            onEvent(SettingsEvent.OpenBatterySettings)
        })
    }
}

@Composable
private fun BackupCard(
    onExport: () -> Unit,
    onImport: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier) {
        Text("LIBRARY BACKUP", style = MaterialTheme.typography.labelMedium, color = LinearColors.InkSubtle)
        Spacer(modifier = Modifier.height(Dimens.xs))
        Text(
            text = "Export or import Dictionary, Snippets, and custom Styles as JSON.",
            style = MaterialTheme.typography.bodySmall,
            color = LinearColors.InkSubtle,
        )
        Spacer(modifier = Modifier.height(Dimens.sm))
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.xs)) {
            LinearSecondaryButton(text = "Export JSON", onClick = onExport)
            LinearSecondaryButton(text = "Import JSON", onClick = onImport)
        }
    }
}

@Composable
private fun SettingsNavRow(
    title: String,
    value: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clickable(onClick = onClick)
            .padding(vertical = Dimens.sm),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Column(modifier = Modifier.weight(1f)) {
            Text(text = title, style = MaterialTheme.typography.bodyLarge, color = LinearColors.Ink)
            Text(text = value, style = LinearMonoStyle, color = LinearColors.InkSubtle)
        }
        Icon(Icons.Rounded.ChevronRight, contentDescription = null, tint = LinearColors.InkSubtle)
    }
}

@Composable
private fun SettingsSwitchRow(
    title: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = Dimens.xs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween,
    ) {
        Text(text = title, style = MaterialTheme.typography.bodyLarge, color = LinearColors.Ink)
        Switch(
            checked = checked,
            onCheckedChange = onCheckedChange,
            colors = SwitchDefaults.colors(
                checkedThumbColor = LinearColors.OnPrimary,
                checkedTrackColor = LinearColors.Primary,
                uncheckedThumbColor = LinearColors.InkSubtle,
                uncheckedTrackColor = LinearColors.Surface3,
            ),
        )
    }
}

private fun openBatterySettings(context: Context) {
    val intent = Intent(Settings.ACTION_IGNORE_BATTERY_OPTIMIZATION_SETTINGS)
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
    runCatching { context.startActivity(intent) }
}

@Preview(showBackground = true)
@Composable
private fun SettingsScreenPreview() {
    LinearTheme {
        SettingsScreen(
            state = SettingsUiState(maskedApiKey = "gsk_demo...RnOE"),
            dialogState = SettingsDialogState.Closed,
            onDialogChange = {},
            onEvent = {},
        )
    }
}
