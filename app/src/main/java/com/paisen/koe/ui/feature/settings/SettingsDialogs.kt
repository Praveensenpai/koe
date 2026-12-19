package com.paisen.koe.ui.feature.settings

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.LanguageFamily
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearMonoStyle
import com.paisen.koe.ui.designsystem.LinearPrimaryButton
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.toImmutableList

/** Choice item displayed inside Settings picker dialogs. */
data class PickerOption(
    val id: String,
    val title: String,
    val subtitle: String? = null,
)

/** Active dialog mode inside SettingsScreen. */
sealed interface SettingsDialogState {
    data object Closed : SettingsDialogState
    data object EditApiKey : SettingsDialogState
    data object PickSttModel : SettingsDialogState
    data object PickCleanupModel : SettingsDialogState
    data object PickLanguage : SettingsDialogState
}

/** Routes SettingsDialogState to the active modal dialog. */
@Composable
fun SettingsDialogHost(
    dialogState: SettingsDialogState,
    state: SettingsUiState,
    onDismiss: () -> Unit,
    onEvent: (SettingsEvent) -> Unit,
) {
    when (dialogState) {
        SettingsDialogState.Closed -> Unit
        SettingsDialogState.EditApiKey -> ApiKeyEditorDialog(
            isVerifying = state.isVerifyingKey,
            errorMessage = state.keyDialogError,
            onDismiss = onDismiss,
            onConfirm = { onEvent(SettingsEvent.SaveNewKey(it)) },
        )
        SettingsDialogState.PickSttModel -> OptionPickerDialog(
            title = "STT Model",
            options = GroqCatalog.sttModels.map { PickerOption(it.id, it.label, it.hint) }.toImmutableList(),
            selectedId = state.settings.sttModel,
            onDismiss = onDismiss,
            onSelect = { onEvent(SettingsEvent.SelectSttModel(it)) },
        )
        SettingsDialogState.PickCleanupModel -> OptionPickerDialog(
            title = "Cleanup Model",
            options = GroqCatalog.cleanupModels.map { PickerOption(it.id, it.label, it.hint) }.toImmutableList(),
            selectedId = state.settings.cleanupModel,
            onDismiss = onDismiss,
            onSelect = { onEvent(SettingsEvent.SelectCleanupModel(it)) },
        )
        SettingsDialogState.PickLanguage -> MultiLanguagePickerDialog(
            selectedLanguages = state.settings.selectedLanguages,
            onDismiss = onDismiss,
            onToggleLanguage = { onEvent(SettingsEvent.ToggleLanguage(it)) },
        )
    }
}

/** Modal dialog for entering and live-verifying a replacement Groq API key. */
@Composable
fun ApiKeyEditorDialog(
    isVerifying: Boolean,
    errorMessage: String?,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit,
) {
    var input by rememberSaveable { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LinearColors.Surface1,
        titleContentColor = LinearColors.Ink,
        title = { Text("Groq API Key", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                OutlinedTextField(
                    value = input,
                    onValueChange = { input = it },
                    modifier = Modifier.fillMaxWidth(),
                    singleLine = true,
                    placeholder = { Text("gsk_...", style = LinearMonoStyle) },
                    textStyle = LinearMonoStyle.copy(color = LinearColors.Ink),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = LinearColors.PrimaryFocus,
                        unfocusedBorderColor = LinearColors.HairlineStrong,
                        focusedContainerColor = LinearColors.Surface2,
                        unfocusedContainerColor = LinearColors.Surface2,
                        focusedTextColor = LinearColors.Ink,
                        unfocusedTextColor = LinearColors.Ink,
                    ),
                )
                if (!errorMessage.isNullOrBlank()) {
                    Text(
                        text = errorMessage,
                        style = MaterialTheme.typography.bodySmall,
                        color = LinearColors.Error,
                    )
                }
            }
        },
        confirmButton = {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
            ) {
                if (isVerifying) {
                    CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
                }
                LinearPrimaryButton(
                    text = if (isVerifying) "Verifying..." else "Verify & Save",
                    enabled = input.isNotBlank() && !isVerifying,
                    onClick = { onConfirm(input) },
                )
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LinearColors.InkSubtle)
            }
        },
    )
}

/** Modal selection list used for STT model, cleanup model, and language pickers. */
@Composable
fun OptionPickerDialog(
    title: String,
    options: ImmutableList<PickerOption>,
    selectedId: String,
    onDismiss: () -> Unit,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        containerColor = LinearColors.Surface1,
        titleContentColor = LinearColors.Ink,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn(verticalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                items(items = options, key = { it.id }) { option ->
                    val selected = option.id == selectedId
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable {
                                onSelect(option.id)
                                onDismiss()
                            }
                            .padding(vertical = Dimens.xs),
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = option.title,
                                style = MaterialTheme.typography.bodyLarge,
                                color = LinearColors.Ink,
                            )
                            if (!option.subtitle.isNullOrBlank()) {
                                Text(
                                    text = option.subtitle,
                                    style = MaterialTheme.typography.bodySmall,
                                    color = LinearColors.InkSubtle,
                                )
                            }
                        }
                        if (selected) {
                            Icon(
                                imageVector = Icons.Rounded.Check,
                                contentDescription = "Selected",
                                tint = LinearColors.PrimaryHover,
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Close", color = LinearColors.InkSubtle)
            }
        },
    )
}

/** Multi-select language and script picker dialog matching the onboarding language families. */
@Composable
fun MultiLanguagePickerDialog(
    selectedLanguages: ImmutableSet<String>,
    onDismiss: () -> Unit,
    onToggleLanguage: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    AlertDialog(
        onDismissRequest = onDismiss,
        modifier = modifier,
        containerColor = LinearColors.Surface1,
        titleContentColor = LinearColors.Ink,
        title = { Text("Languages & Scripts", style = MaterialTheme.typography.titleLarge) },
        text = {
            LazyColumn(
                modifier = Modifier.heightIn(max = 380.dp),
                verticalArrangement = Arrangement.spacedBy(Dimens.xs),
            ) {
                items(items = GroqCatalog.languageFamilies, key = { it.id }) { family ->
                    LanguageFamilyDialogItem(
                        family = family,
                        selectedLanguages = selectedLanguages,
                        onToggleLanguage = onToggleLanguage,
                    )
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Done", color = LinearColors.PrimaryHover)
            }
        },
    )
}

@Composable
private fun LanguageFamilyDialogItem(
    family: LanguageFamily,
    selectedLanguages: ImmutableSet<String>,
    onToggleLanguage: (String) -> Unit,
) {
    val activeCode = family.activeCode(selectedLanguages)
    val checked = activeCode != null
    val toggleCode = activeCode ?: family.romanCode ?: family.nativeCode
    Column(modifier = Modifier.fillMaxWidth()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .clickable { onToggleLanguage(toggleCode) }
                .padding(vertical = Dimens.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Checkbox(
                checked = checked,
                onCheckedChange = null,
                colors = CheckboxDefaults.colors(
                    checkedColor = LinearColors.Primary,
                    uncheckedColor = LinearColors.HairlineStrong,
                    checkmarkColor = LinearColors.OnPrimary,
                ),
            )
            Text(
                text = family.title,
                style = MaterialTheme.typography.bodyMedium,
                color = LinearColors.Ink,
            )
        }
        if (checked && family.hasScriptChoice) {
            DialogScriptToggleRow(
                family = family,
                useRoman = family.isRomanSelected(selectedLanguages),
                onToggleLanguage = onToggleLanguage,
            )
        }
    }
}

@Composable
private fun DialogScriptToggleRow(
    family: LanguageFamily,
    useRoman: Boolean,
    onToggleLanguage: (String) -> Unit,
) {
    val romanCode = family.romanCode ?: return
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(start = 36.dp, bottom = Dimens.xxs),
        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        ScriptPill(
            label = family.romanLabel ?: "Roman",
            selected = useRoman,
            onClick = { if (!useRoman) onToggleLanguage(romanCode) },
        )
        ScriptPill(
            label = family.nativeScriptLabel ?: family.title,
            selected = !useRoman,
            onClick = { if (useRoman) onToggleLanguage(family.nativeCode) },
        )
    }
}

@Composable
private fun ScriptPill(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
) {
    Surface(
        modifier = Modifier.clickable(onClick = onClick),
        shape = RoundedCornerShape(Dimens.radiusMd),
        color = if (selected) LinearColors.Surface3 else LinearColors.Canvas,
        border = BorderStroke(
            Dimens.hairline,
            if (selected) LinearColors.PrimaryHover else LinearColors.HairlineStrong,
        ),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelSmall,
            color = if (selected) LinearColors.Ink else LinearColors.InkSubtle,
            modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xxs),
        )
    }
}
