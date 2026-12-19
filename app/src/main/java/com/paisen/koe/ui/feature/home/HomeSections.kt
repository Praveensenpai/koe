package com.paisen.koe.ui.feature.home

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.ContentCopy
import androidx.compose.material.icons.rounded.Mic
import androidx.compose.material.icons.rounded.Stop
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.SwitchDefaults
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.model.HomeStats
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.LinearCard
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearMonoStyle
import com.paisen.koe.ui.designsystem.LinearPrimaryButton
import com.paisen.koe.ui.designsystem.LinearStatusBadge
import com.paisen.koe.ui.designsystem.LiveWaveformBars
import kotlinx.collections.immutable.ImmutableList
import kotlinx.collections.immutable.ImmutableSet

@Composable
internal fun BubbleMasterCard(
    enabled: Boolean,
    activeStyleName: String,
    selectedLanguages: ImmutableSet<String>,
    onToggle: (Boolean) -> Unit,
    onPickLanguage: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(
        modifier = modifier,
        borderColor = if (enabled) LinearColors.Primary else LinearColors.Hairline,
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween,
        ) {
            Column(
                modifier = Modifier.weight(1f),
                verticalArrangement = Arrangement.spacedBy(Dimens.xxs),
            ) {
                Text(
                    text = "Floating Bubble",
                    style = MaterialTheme.typography.titleLarge,
                    color = LinearColors.Ink,
                )
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    LinearStatusBadge(
                        text = if (enabled) "Active" else "Off",
                        accentColor = if (enabled) LinearColors.Success else LinearColors.InkSubtle,
                    )
                    LinearStatusBadge(
                        text = activeStyleName,
                        accentColor = LinearColors.PrimaryHover,
                    )
                    LinearStatusBadge(
                        text = GroqCatalog.formatLanguageBadge(selectedLanguages),
                        accentColor = LinearColors.Ink,
                        modifier = Modifier.clickable(onClick = onPickLanguage),
                    )
                }
            }
            Switch(
                checked = enabled,
                onCheckedChange = onToggle,
                colors = SwitchDefaults.colors(
                    checkedThumbColor = LinearColors.OnPrimary,
                    checkedTrackColor = LinearColors.Primary,
                    uncheckedThumbColor = LinearColors.InkSubtle,
                    uncheckedTrackColor = LinearColors.Surface3,
                ),
            )
        }
    }
}

@Composable
internal fun StylePillRow(
    styles: ImmutableList<StylePreset>,
    activeStyleId: String,
    onSelect: (String) -> Unit,
    modifier: Modifier = Modifier,
) {
    LazyRow(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        items(items = styles, key = { it.id }) { style ->
            val selected = style.id == activeStyleId
            Surface(
                modifier = Modifier.clickable { onSelect(style.id) },
                shape = RoundedCornerShape(999.dp),
                color = if (selected) LinearColors.Surface2 else LinearColors.Surface1,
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
                    Icon(
                        imageVector = Icons.Rounded.AutoAwesome,
                        contentDescription = null,
                        tint = if (selected) LinearColors.PrimaryHover else LinearColors.InkSubtle,
                        modifier = Modifier.size(14.dp),
                    )
                    Text(
                        text = style.name,
                        style = MaterialTheme.typography.bodySmall,
                        color = if (selected) LinearColors.Ink else LinearColors.InkSubtle,
                    )
                }
            }
        }
    }
}

@Composable
internal fun StatsSummaryRow(
    stats: HomeStats,
    modifier: Modifier = Modifier,
) {
    val timeLabel = if (stats.timeSavedSeconds < 60L) {
        "${stats.timeSavedSeconds}s"
    } else {
        "${stats.timeSavedSeconds / 60L}m"
    }
    val latencyLabel = if (stats.avgLatencyMs > 0L) "${stats.avgLatencyMs}ms" else "--"

    Row(
        modifier = modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
    ) {
        StatTile(label = "WORDS", value = stats.totalWords.toString(), modifier = Modifier.weight(1f))
        StatTile(label = "SAVED", value = timeLabel, modifier = Modifier.weight(1f))
        StatTile(label = "AVG LATENCY", value = latencyLabel, modifier = Modifier.weight(1f))
    }
}

@Composable
private fun StatTile(
    label: String,
    value: String,
    modifier: Modifier = Modifier,
) {
    LinearCard(
        modifier = modifier,
        contentPadding = PaddingValues(Dimens.sm),
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodySmall,
            color = LinearColors.InkTertiary,
            maxLines = 1,
        )
        Spacer(modifier = Modifier.height(Dimens.xxs))
        Text(
            text = value,
            style = LinearMonoStyle.copy(color = LinearColors.Ink),
            maxLines = 1,
        )
    }
}

@Composable
internal fun DictationSandboxCard(
    state: HomeUiState,
    onTextChanged: (String) -> Unit,
    onToggleMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(modifier = modifier) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.SpaceBetween,
            verticalAlignment = Alignment.CenterVertically,
        ) {
            Text(
                text = "Dictation Sandbox",
                style = MaterialTheme.typography.titleMedium,
                color = LinearColors.Ink,
            )
            if (!state.sandboxStatus.isNullOrBlank()) {
                Text(
                    text = state.sandboxStatus,
                    style = LinearMonoStyle,
                    color = LinearColors.PrimaryHover,
                )
            }
        }
        Spacer(modifier = Modifier.height(Dimens.xs))
        OutlinedTextField(
            value = state.sandboxText,
            onValueChange = onTextChanged,
            modifier = Modifier.fillMaxWidth(),
            minLines = 3,
            maxLines = 5,
            placeholder = { Text("Tap Dictate below to test voice typing") },
            colors = OutlinedTextFieldDefaults.colors(
                focusedBorderColor = LinearColors.PrimaryFocus,
                unfocusedBorderColor = LinearColors.Hairline,
                focusedContainerColor = LinearColors.Surface2,
                unfocusedContainerColor = LinearColors.Surface2,
                focusedTextColor = LinearColors.Ink,
                unfocusedTextColor = LinearColors.Ink,
            ),
        )
        Spacer(modifier = Modifier.height(Dimens.sm))
        SandboxMicRow(state = state, onToggleMic = onToggleMic)
    }
}

@Composable
private fun SandboxMicRow(
    state: HomeUiState,
    onToggleMic: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier.fillMaxWidth(),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.sm),
    ) {
        LinearPrimaryButton(
            text = when {
                state.isProcessingSandbox -> "Processing..."
                state.isRecordingSandbox -> "Stop & Transcribe"
                else -> "Dictate"
            },
            onClick = onToggleMic,
            enabled = !state.isProcessingSandbox,
        )
        if (state.isRecordingSandbox) {
            LiveWaveformBars(amplitude = state.sandboxAmplitude, modifier = Modifier.weight(1f))
            Icon(
                imageVector = Icons.Rounded.Stop,
                contentDescription = null,
                tint = LinearColors.Error,
                modifier = Modifier.size(18.dp),
            )
        } else {
            Icon(
                imageVector = Icons.Rounded.Mic,
                contentDescription = null,
                tint = LinearColors.InkSubtle,
                modifier = Modifier.size(18.dp),
            )
            Text(
                text = "${state.activeStyle.name} · ${GroqCatalog.formatLanguageBadge(state.selectedLanguages)}",
                style = MaterialTheme.typography.bodySmall,
                color = LinearColors.InkSubtle,
            )
        }
    }
}

@Composable
internal fun RecentDictationRow(
    entry: DictationEntry,
    onCopy: () -> Unit,
    modifier: Modifier = Modifier,
) {
    LinearCard(
        modifier = modifier,
        contentPadding = PaddingValues(Dimens.sm),
    ) {
        Row(
            modifier = Modifier.fillMaxWidth(),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = entry.finalText,
                    style = MaterialTheme.typography.bodyMedium,
                    color = LinearColors.Ink,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Spacer(modifier = Modifier.height(Dimens.xxs))
                Text(
                    text = "${entry.styleName} · ${entry.sttMs + entry.llmMs}ms · ${entry.wordCount}w",
                    style = LinearMonoStyle,
                    color = LinearColors.InkSubtle,
                )
            }
            IconButton(onClick = onCopy) {
                Icon(
                    imageVector = Icons.Rounded.ContentCopy,
                    contentDescription = "Copy dictation",
                    tint = LinearColors.InkMuted,
                )
            }
        }
    }
}
