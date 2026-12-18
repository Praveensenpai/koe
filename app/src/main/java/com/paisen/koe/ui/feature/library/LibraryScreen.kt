package com.paisen.koe.ui.feature.library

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
import androidx.compose.foundation.lazy.items
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Add
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisen.koe.domain.model.AppStyleMapping
import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearCard
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearMonoStyle
import com.paisen.koe.ui.designsystem.LinearPrimaryButton
import com.paisen.koe.ui.designsystem.LinearSecondaryButton
import com.paisen.koe.ui.designsystem.LinearSegmentedControl
import com.paisen.koe.ui.designsystem.LinearStatusBadge
import com.paisen.koe.ui.designsystem.LinearTheme
import kotlinx.collections.immutable.persistentListOf
import kotlinx.collections.immutable.toImmutableList

/** Events emitted from LibraryScreen. */
sealed interface LibraryEvent {
    data class SelectTab(val tab: LibraryTab) : LibraryEvent
    data class SaveDict(val id: Long, val spoken: String, val replacement: String) : LibraryEvent
    data class DeleteDict(val id: Long) : LibraryEvent
    data class SaveSnippet(val id: Long, val trigger: String, val expansion: String) : LibraryEvent
    data class DeleteSnippet(val id: Long) : LibraryEvent
    data class SaveStyle(val id: String?, val name: String, val instructions: String) : LibraryEvent
    data class DeleteStyle(val id: String) : LibraryEvent
    data class SaveAppMapping(val packageName: String, val appLabel: String, val styleId: String) : LibraryEvent
    data class DeleteAppMapping(val packageName: String) : LibraryEvent
    data object AddSuggestedMappings : LibraryEvent
}

/** Route connecting LibraryViewModel to LibraryScreen. */
@Composable
fun LibraryRoute(viewModel: LibraryViewModel) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    LibraryScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is LibraryEvent.SelectTab -> viewModel.onSelectTab(event.tab)
                is LibraryEvent.SaveDict ->
                    viewModel.saveDictEntry(event.id, event.spoken, event.replacement)
                is LibraryEvent.DeleteDict -> viewModel.deleteDictEntry(event.id)
                is LibraryEvent.SaveSnippet ->
                    viewModel.saveSnippet(event.id, event.trigger, event.expansion)
                is LibraryEvent.DeleteSnippet -> viewModel.deleteSnippet(event.id)
                is LibraryEvent.SaveStyle ->
                    viewModel.saveCustomStyle(event.id, event.name, event.instructions)
                is LibraryEvent.DeleteStyle -> viewModel.deleteCustomStyle(event.id)
                is LibraryEvent.SaveAppMapping ->
                    viewModel.saveAppMapping(event.packageName, event.appLabel, event.styleId)
                is LibraryEvent.DeleteAppMapping -> viewModel.deleteAppMapping(event.packageName)
                LibraryEvent.AddSuggestedMappings -> viewModel.addSuggestedMappings()
            }
        },
    )
}

/** Stateless Library screen for Dictionary, Snippets, Styles, and App-Aware Auto-Style. */
@Composable
fun LibraryScreen(
    state: LibraryUiState,
    onEvent: (LibraryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    var dialog by remember { mutableStateOf<LibraryDialogState>(LibraryDialogState.Closed) }
    val tabLabels = remember { LibraryTab.entries.map { it.label }.toImmutableList() }

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinearColors.Canvas)
            .padding(horizontal = Dimens.md, vertical = Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.md),
    ) {
        LibraryHeaderRow(
            tab = state.selectedTab,
            onAddClick = {
                dialog = when (state.selectedTab) {
                    LibraryTab.DICTIONARY -> LibraryDialogState.EditDictionary()
                    LibraryTab.SNIPPETS -> LibraryDialogState.EditSnippet()
                    LibraryTab.STYLES -> LibraryDialogState.EditStyle()
                }
            },
        )
        LinearSegmentedControl(
            options = tabLabels,
            selectedIndex = state.selectedTab.ordinal,
            onSelect = { index -> onEvent(LibraryEvent.SelectTab(LibraryTab.entries[index])) },
        )
        LibraryTabContent(
            state = state,
            onOpenDialog = { dialog = it },
            onEvent = onEvent,
            modifier = Modifier.weight(1f),
        )
    }

    LibraryDialogHost(
        dialog = dialog,
        styles = state.styles,
        onDismiss = { dialog = LibraryDialogState.Closed },
        onEvent = onEvent,
    )
}

@Composable
private fun LibraryHeaderRow(
    tab: LibraryTab,
    onAddClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val addLabel = when (tab) {
        LibraryTab.DICTIONARY -> "Add Word"
        LibraryTab.SNIPPETS -> "Add Snippet"
        LibraryTab.STYLES -> "New Style"
    }
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "Library",
            style = MaterialTheme.typography.headlineMedium,
            color = LinearColors.Ink,
        )
        LinearPrimaryButton(text = addLabel, onClick = onAddClick)
    }
}

@Composable
private fun LibraryTabContent(
    state: LibraryUiState,
    onOpenDialog: (LibraryDialogState) -> Unit,
    onEvent: (LibraryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = Dimens.lg),
        verticalArrangement = Arrangement.spacedBy(Dimens.sm),
    ) {
        when (state.selectedTab) {
            LibraryTab.DICTIONARY -> {
                if (state.dictionary.isEmpty()) {
                    item(key = "dict_empty") {
                        EmptyLibraryCard("Add names, jargon, or Hinglish spellings to seed Whisper and replacements.")
                    }
                } else {
                    items(items = state.dictionary, key = { it.id }) { entry ->
                        DictionaryRowCard(
                            entry = entry,
                            onEdit = { onOpenDialog(LibraryDialogState.EditDictionary(entry)) },
                            onDelete = { onEvent(LibraryEvent.DeleteDict(entry.id)) },
                        )
                    }
                }
            }
            LibraryTab.SNIPPETS -> {
                if (state.snippets.isEmpty()) {
                    item(key = "snip_empty") {
                        EmptyLibraryCard("Add voice triggers like \"my email\" to expand into full text.")
                    }
                } else {
                    items(items = state.snippets, key = { it.id }) { snippet ->
                        SnippetRowCard(
                            snippet = snippet,
                            onEdit = { onOpenDialog(LibraryDialogState.EditSnippet(snippet)) },
                            onDelete = { onEvent(LibraryEvent.DeleteSnippet(snippet.id)) },
                        )
                    }
                }
            }
            LibraryTab.STYLES -> {
                items(items = state.styles, key = { it.id }) { style ->
                    StyleRowCard(
                        style = style,
                        onEdit = {
                            if (style.isEditable) onOpenDialog(LibraryDialogState.EditStyle(style))
                        },
                        onDelete = { onEvent(LibraryEvent.DeleteStyle(style.id)) },
                    )
                }
                item(key = "app_mapping_header") {
                    AppMappingsHeader(
                        onAddMapping = { onOpenDialog(LibraryDialogState.AddAppMapping) },
                        onSeedDefaults = { onEvent(LibraryEvent.AddSuggestedMappings) },
                    )
                }
                items(items = state.appMappings, key = { it.packageName }) { mapping ->
                    AppMappingRowCard(
                        mapping = mapping,
                        styleName = state.styles.firstOrNull { it.id == mapping.styleId }?.name ?: mapping.styleId,
                        onDelete = { onEvent(LibraryEvent.DeleteAppMapping(mapping.packageName)) },
                    )
                }
            }
        }
    }
}

@Composable
private fun DictionaryRowCard(
    entry: DictEntry,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier.clickable(onClick = onEdit)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = entry.spoken, style = LinearMonoStyle, color = LinearColors.InkSubtle)
                Text(text = entry.replacement, style = MaterialTheme.typography.titleMedium, color = LinearColors.Ink)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete word", tint = LinearColors.InkSubtle)
            }
        }
    }
}

@Composable
private fun SnippetRowCard(
    snippet: Snippet,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier.clickable(onClick = onEdit)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = snippet.trigger, style = LinearMonoStyle, color = LinearColors.PrimaryHover)
                Text(text = snippet.expansion, style = MaterialTheme.typography.bodyMedium, color = LinearColors.Ink)
            }
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete snippet", tint = LinearColors.InkSubtle)
            }
        }
    }
}

@Composable
private fun StyleRowCard(
    style: StylePreset,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier.clickable(enabled = style.isEditable, onClick = onEdit)) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = style.name, style = MaterialTheme.typography.titleMedium, color = LinearColors.Ink)
                    LinearStatusBadge(text = if (style.isBuiltIn) "Preset" else "Custom")
                }
                Spacer(modifier = Modifier.height(Dimens.xxs))
                Text(text = style.instructions, style = MaterialTheme.typography.bodySmall, color = LinearColors.InkSubtle)
            }
            if (style.isEditable) {
                IconButton(onClick = onDelete) {
                    Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete style", tint = LinearColors.InkSubtle)
                }
            }
        }
    }
}

@Composable
private fun AppMappingsHeader(
    onAddMapping: () -> Unit,
    onSeedDefaults: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Dimens.sm),
        verticalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        Text(
            text = "APP-AWARE AUTO-STYLE",
            style = MaterialTheme.typography.labelMedium,
            color = LinearColors.InkSubtle,
        )
        Row(horizontalArrangement = Arrangement.spacedBy(Dimens.xs)) {
            LinearSecondaryButton(text = "Add App", onClick = onAddMapping)
            LinearSecondaryButton(text = "Add Defaults", onClick = onSeedDefaults)
        }
    }
}

@Composable
private fun AppMappingRowCard(
    mapping: AppStyleMapping,
    styleName: String,
    onDelete: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(text = mapping.appLabel, style = MaterialTheme.typography.titleMedium, color = LinearColors.Ink)
                Text(text = mapping.packageName, style = LinearMonoStyle, color = LinearColors.InkSubtle)
            }
            LinearStatusBadge(text = styleName, accentColor = LinearColors.PrimaryHover)
            IconButton(onClick = onDelete) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Remove app mapping", tint = LinearColors.InkSubtle)
            }
        }
    }
}

@Composable
private fun EmptyLibraryCard(
    message: String,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Icon(Icons.Rounded.Add, contentDescription = null, tint = LinearColors.InkSubtle)
            Text(text = message, style = MaterialTheme.typography.bodySmall, color = LinearColors.InkSubtle)
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LibraryScreenPreview() {
    LinearTheme {
        LibraryScreen(
            state = LibraryUiState(
                dictionary = persistentListOf(DictEntry(1, "koe", "Koe", 1L)),
                snippets = persistentListOf(Snippet(1, "my email", "hi@example.com", 1L)),
            ),
            onEvent = {},
        )
    }
}
