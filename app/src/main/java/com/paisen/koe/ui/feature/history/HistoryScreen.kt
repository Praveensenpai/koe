package com.paisen.koe.ui.feature.history

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.BorderStroke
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
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.DeleteOutline
import androidx.compose.material.icons.rounded.Search
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearCard
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearMonoStyle
import com.paisen.koe.ui.designsystem.LinearStatusBadge
import com.paisen.koe.ui.designsystem.LinearTheme
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.persistentListOf

/** User actions emitted from HistoryScreen. */
sealed interface HistoryEvent {
    data class QueryChanged(val query: String) : HistoryEvent
    data class ToggleExpand(val id: Long) : HistoryEvent
    data class Copy(val text: String) : HistoryEvent
    data class Delete(val id: Long) : HistoryEvent
    data object ClearAll : HistoryEvent
    data class Restyle(val entry: DictationEntry, val style: StylePreset) : HistoryEvent
}

/** Route wiring HistoryViewModel to HistoryScreen. */
@Composable
fun HistoryRoute(
    viewModel: HistoryViewModel,
    snackbarHostState: SnackbarHostState,
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    LaunchedEffect(viewModel) {
        viewModel.effects.collect { effect ->
            when (effect) {
                is HistoryEffect.CopyText -> {
                    val cb = context.getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
                    cb?.setPrimaryClip(ClipData.newPlainText("Koe", effect.text))
                }
                is HistoryEffect.ShowMessage -> snackbarHostState.showSnackbar(effect.message)
            }
        }
    }

    HistoryScreen(
        state = state,
        onEvent = { event ->
            when (event) {
                is HistoryEvent.QueryChanged -> viewModel.onQueryChanged(event.query)
                is HistoryEvent.ToggleExpand -> viewModel.onToggleExpand(event.id)
                is HistoryEvent.Copy -> viewModel.onCopy(event.text)
                is HistoryEvent.Delete -> viewModel.onDelete(event.id)
                HistoryEvent.ClearAll -> viewModel.onClearAll()
                is HistoryEvent.Restyle -> viewModel.onRestyle(event.entry, event.style)
            }
        },
    )
}

/** Searchable dictation history screen with expandable Raw vs Cleaned diff and Re-style. */
@Composable
fun HistoryScreen(
    state: HistoryUiState,
    onEvent: (HistoryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxSize()
            .background(LinearColors.Canvas)
            .padding(horizontal = Dimens.md, vertical = Dimens.md),
        verticalArrangement = Arrangement.spacedBy(Dimens.sm),
    ) {
        HistoryHeader(
            hasEntries = state.entries.isNotEmpty(),
            onClearAll = { onEvent(HistoryEvent.ClearAll) },
        )
        HistorySearchField(
            query = state.searchQuery,
            onQueryChanged = { onEvent(HistoryEvent.QueryChanged(it)) },
        )
        HistoryList(
            state = state,
            onEvent = onEvent,
            modifier = Modifier.weight(1f),
        )
    }
}

@Composable
private fun HistoryHeader(
    hasEntries: Boolean,
    onClearAll: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Text(
            text = "History",
            style = MaterialTheme.typography.headlineMedium,
            color = LinearColors.Ink,
        )
        if (hasEntries) {
            TextButton(onClick = onClearAll) {
                Text("Clear all", color = LinearColors.InkSubtle)
            }
        }
    }
}

@Composable
private fun HistorySearchField(
    query: String,
    onQueryChanged: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    OutlinedTextField(
        value = query,
        onValueChange = onQueryChanged,
        modifier = modifier.fillMaxWidth(),
        singleLine = true,
        placeholder = { Text("Search dictations, apps, styles") },
        leadingIcon = {
            Icon(Icons.Rounded.Search, contentDescription = null, tint = LinearColors.InkSubtle)
        },
        colors = OutlinedTextFieldDefaults.colors(
            focusedBorderColor = LinearColors.PrimaryFocus,
            unfocusedBorderColor = LinearColors.Hairline,
            focusedContainerColor = LinearColors.Surface1,
            unfocusedContainerColor = LinearColors.Surface1,
            focusedTextColor = LinearColors.Ink,
            unfocusedTextColor = LinearColors.Ink,
        ),
    )
}

@Composable
private fun HistoryList(
    state: HistoryUiState,
    onEvent: (HistoryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyColumn(
        modifier = modifier.fillMaxWidth(),
        contentPadding = PaddingValues(bottom = Dimens.lg),
        verticalArrangement = Arrangement.spacedBy(Dimens.sm),
    ) {
        if (state.entries.isEmpty()) {
            item(key = "empty_history") {
                LinearCard {
                    Text(
                        text = if (state.searchQuery.isBlank()) "No dictations recorded yet." else "No matching dictations.",
                        style = MaterialTheme.typography.bodySmall,
                        color = LinearColors.InkSubtle,
                    )
                }
            }
        } else {
            items(items = state.entries, key = { it.id }) { entry ->
                HistoryEntryCard(
                    entry = entry,
                    expanded = state.expandedEntryId == entry.id,
                    isRestyling = state.restylingEntryId == entry.id,
                    styles = state.styles,
                    onEvent = onEvent,
                )
            }
        }
    }
}

@Composable
private fun HistoryEntryCard(
    entry: DictationEntry,
    expanded: Boolean,
    isRestyling: Boolean,
    styles: ImmutableList<StylePreset>,
    onEvent: (HistoryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(
        modifier = modifier.clickable { onEvent(HistoryEvent.ToggleExpand(entry.id)) },
    ) {
        HistoryCardMetaRow(
            entry = entry,
            onCopy = { onEvent(HistoryEvent.Copy(entry.finalText)) },
        )
        Spacer(modifier = Modifier.height(Dimens.xs))
        Text(
            text = entry.finalText,
            style = MaterialTheme.typography.bodyLarge,
            color = LinearColors.Ink,
        )
        AnimatedVisibility(visible = expanded) {
            HistoryExpandedDetail(
                entry = entry,
                isRestyling = isRestyling,
                styles = styles,
                onEvent = onEvent,
            )
        }
    }
}

@Composable
private fun HistoryCardMetaRow(
    entry: DictationEntry,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        LinearStatusBadge(text = entry.appLabel ?: "Koe")
        LinearStatusBadge(text = entry.styleName, accentColor = LinearColors.PrimaryHover)
        Spacer(modifier = Modifier.weight(1f))
        Text(
            text = "${entry.sttMs}+${entry.llmMs}ms",
            style = LinearMonoStyle,
            color = LinearColors.InkSubtle,
        )
        IconButton(onClick = onCopy) {
            Icon(
                imageVector = Icons.Rounded.ContentCopy,
                contentDescription = "Copy text",
                tint = LinearColors.InkMuted,
                modifier = Modifier.size(18.dp),
            )
        }
    }
}

@Composable
private fun HistoryExpandedDetail(
    entry: DictationEntry,
    isRestyling: Boolean,
    styles: ImmutableList<StylePreset>,
    onEvent: (HistoryEvent) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(top = Dimens.sm),
        verticalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        HorizontalDivider(color = LinearColors.Hairline)
        Text(text = "RAW TRANSCRIPT", style = MaterialTheme.typography.bodySmall, color = LinearColors.InkTertiary)
        Text(text = entry.rawText, style = LinearMonoStyle, color = LinearColors.InkSubtle)
        Text(text = "RE-STYLE", style = MaterialTheme.typography.bodySmall, color = LinearColors.InkTertiary)
        if (isRestyling) {
            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp)
        } else {
            RestyleRow(
                styles = styles,
                activeStyleId = entry.styleId,
                onSelect = { style -> onEvent(HistoryEvent.Restyle(entry, style)) },
            )
        }
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
            IconButton(onClick = { onEvent(HistoryEvent.Delete(entry.id)) }) {
                Icon(Icons.Rounded.DeleteOutline, contentDescription = "Delete entry", tint = LinearColors.Error)
            }
        }
    }
}

@Composable
private fun RestyleRow(
    styles: ImmutableList<StylePreset>,
    activeStyleId: String,
    onSelect: (StylePreset) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        items(items = styles, key = { it.id }) { style ->
            val active = style.id == activeStyleId
            Surface(
                modifier = Modifier.clickable { onSelect(style) },
                shape = RoundedCornerShape(999.dp),
                color = if (active) LinearColors.Surface3 else LinearColors.Surface2,
                border = BorderStroke(
                    Dimens.hairline,
                    if (active) LinearColors.Primary else LinearColors.Hairline,
                ),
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

@Preview(showBackground = true)
@Composable
private fun HistoryScreenPreview() {
    LinearTheme {
        HistoryScreen(
            state = HistoryUiState(
                entries = persistentListOf(
                    DictationEntry(
                        id = 1L,
                        rawText = "um let's meet at five actually six",
                        cleanedText = "let's meet at five actually six",
                        finalText = "Let's meet at 6.",
                        appPackage = "com.whatsapp",
                        appLabel = "WhatsApp",
                        styleId = "casual",
                        styleName = "Casual",
                        sttMs = 310,
                        llmMs = 190,
                        wordCount = 4,
                        isCommandMode = false,
                        createdAtEpochMs = 1L,
                    ),
                ),
                expandedEntryId = 1L,
            ),
            onEvent = {},
        )
    }
}
