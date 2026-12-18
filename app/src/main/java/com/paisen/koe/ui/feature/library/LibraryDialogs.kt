package com.paisen.koe.ui.feature.library

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.AlertDialog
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
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearPrimaryButton
import kotlinx.collections.immutable.ImmutableList

/** Active modal dialog state inside LibraryScreen. */
sealed interface LibraryDialogState {
    data object Closed : LibraryDialogState
    data class EditDictionary(val entry: DictEntry? = null) : LibraryDialogState
    data class EditSnippet(val snippet: Snippet? = null) : LibraryDialogState
    data class EditStyle(val style: StylePreset? = null) : LibraryDialogState
    data object AddAppMapping : LibraryDialogState
}

/** Renders the active Library add/edit dialog cleanly outside the main screen body. */
@Composable
fun LibraryDialogHost(
    dialog: LibraryDialogState,
    styles: ImmutableList<StylePreset>,
    onDismiss: () -> Unit,
    onEvent: (LibraryEvent) -> Unit,
) {
    when (dialog) {
        LibraryDialogState.Closed -> Unit
        is LibraryDialogState.EditDictionary -> PairEditorDialog(
            title = if (dialog.entry == null) "Add Dictionary Word" else "Edit Dictionary Word",
            firstLabel = "Spoken word",
            secondLabel = "Exact spelling",
            initialFirst = dialog.entry?.spoken.orEmpty(),
            initialSecond = dialog.entry?.replacement.orEmpty(),
            onDismiss = onDismiss,
            onConfirm = { spoken, replacement ->
                onEvent(LibraryEvent.SaveDict(dialog.entry?.id ?: 0L, spoken, replacement))
                onDismiss()
            },
        )
        is LibraryDialogState.EditSnippet -> PairEditorDialog(
            title = if (dialog.snippet == null) "Add Snippet" else "Edit Snippet",
            firstLabel = "Trigger phrase",
            secondLabel = "Expanded text",
            initialFirst = dialog.snippet?.trigger.orEmpty(),
            initialSecond = dialog.snippet?.expansion.orEmpty(),
            onDismiss = onDismiss,
            onConfirm = { trigger, expansion ->
                onEvent(LibraryEvent.SaveSnippet(dialog.snippet?.id ?: 0L, trigger, expansion))
                onDismiss()
            },
        )
        is LibraryDialogState.EditStyle -> PairEditorDialog(
            title = if (dialog.style == null) "New Style" else "Edit Style",
            firstLabel = "Style name",
            secondLabel = "Cleanup instructions",
            initialFirst = dialog.style?.name.orEmpty(),
            initialSecond = dialog.style?.instructions.orEmpty(),
            onDismiss = onDismiss,
            onConfirm = { name, instructions ->
                onEvent(LibraryEvent.SaveStyle(dialog.style?.id, name, instructions))
                onDismiss()
            },
        )
        LibraryDialogState.AddAppMapping -> AppMappingDialog(
            styles = styles,
            onDismiss = onDismiss,
            onConfirm = { pkg, label, styleId ->
                onEvent(LibraryEvent.SaveAppMapping(pkg, label, styleId))
                onDismiss()
            },
        )
    }
}

@Composable
private fun PairEditorDialog(
    title: String,
    firstLabel: String,
    secondLabel: String,
    initialFirst: String,
    initialSecond: String,
    onDismiss: () -> Unit,
    onConfirm: (String, String) -> Unit,
) {
    var first by rememberSaveable(initialFirst) { mutableStateOf(initialFirst) }
    var second by rememberSaveable(initialSecond) { mutableStateOf(initialSecond) }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LinearColors.Surface1,
        titleContentColor = LinearColors.Ink,
        title = { Text(title, style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                DialogTextField(
                    value = first,
                    label = firstLabel,
                    onValueChange = { first = it },
                    singleLine = true,
                    imeAction = ImeAction.Next,
                )
                DialogTextField(
                    value = second,
                    label = secondLabel,
                    onValueChange = { second = it },
                    minLines = 2,
                )
            }
        },
        confirmButton = {
            LinearPrimaryButton(
                text = "Save",
                enabled = first.isNotBlank() && second.isNotBlank(),
                onClick = { onConfirm(first, second) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LinearColors.InkSubtle)
            }
        },
    )
}

@Composable
private fun AppMappingDialog(
    styles: ImmutableList<StylePreset>,
    onDismiss: () -> Unit,
    onConfirm: (packageName: String, appLabel: String, styleId: String) -> Unit,
) {
    var pkg by rememberSaveable { mutableStateOf("") }
    var label by rememberSaveable { mutableStateOf("") }
    var selectedStyleId by rememberSaveable { mutableStateOf(styles.firstOrNull()?.id ?: "clean") }

    AlertDialog(
        onDismissRequest = onDismiss,
        containerColor = LinearColors.Surface1,
        titleContentColor = LinearColors.Ink,
        title = { Text("App Auto-Style", style = MaterialTheme.typography.titleLarge) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.sm)) {
                DialogTextField(value = label, label = "App name (e.g. Slack)", onValueChange = { label = it })
                DialogTextField(value = pkg, label = "Package (e.g. com.Slack)", onValueChange = { pkg = it })
                Text("Style", style = MaterialTheme.typography.bodySmall, color = LinearColors.InkSubtle)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(Dimens.xs)) {
                    items(items = styles, key = { it.id }) { style ->
                        val active = style.id == selectedStyleId
                        Surface(
                            modifier = Modifier.clickable { selectedStyleId = style.id },
                            shape = RoundedCornerShape(999.dp),
                            color = if (active) LinearColors.Primary else LinearColors.Surface2,
                        ) {
                            Text(
                                text = style.name,
                                style = MaterialTheme.typography.bodySmall,
                                color = LinearColors.Ink,
                                modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xs),
                            )
                        }
                    }
                }
            }
        },
        confirmButton = {
            LinearPrimaryButton(
                text = "Save",
                enabled = pkg.isNotBlank() && label.isNotBlank(),
                onClick = { onConfirm(pkg, label, selectedStyleId) },
            )
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancel", color = LinearColors.InkSubtle)
            }
        },
    )
}

@Composable
private fun DialogTextField(
    value: String,
    label: String,
    onValueChange: (String) -> Unit,
    modifier: Modifier = Modifier,
    minLines: Int = 1,
    singleLine: Boolean = false,
    imeAction: ImeAction = ImeAction.Default,
) {
    OutlinedTextField(
        value = value,
        onValueChange = onValueChange,
        modifier = modifier.fillMaxWidth(),
        label = { Text(label) },
        minLines = minLines,
        singleLine = singleLine,
        keyboardOptions = KeyboardOptions(imeAction = imeAction),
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
