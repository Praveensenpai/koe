package com.paisen.koe.service

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.rounded.OpenInNew
import androidx.compose.material.icons.automirrored.rounded.Undo
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.Check
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Language
import androidx.compose.material.icons.rounded.Pause
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.paisen.koe.domain.model.BubbleState
import com.paisen.koe.ui.designsystem.Dimens
import com.paisen.koe.ui.designsystem.KoeLogoMark
import com.paisen.koe.ui.designsystem.LinearColors
import com.paisen.koe.ui.designsystem.LinearMonoStyle
import com.paisen.koe.ui.designsystem.LinearStatusBadge
import com.paisen.koe.ui.designsystem.LinearTheme
import com.paisen.koe.ui.designsystem.LiveWaveformBars

private enum class BubblePhase {
    HIDDEN,
    IDLE,
    QUICK_MENU,
    RECORDING,
    PROCESSING,
    INSERTED,
    ERROR,
}

private fun BubbleState.toPhase(): BubblePhase = when (this) {
    BubbleState.Hidden -> BubblePhase.HIDDEN
    is BubbleState.DockedIdle -> BubblePhase.IDLE
    is BubbleState.QuickMenu -> BubblePhase.QUICK_MENU
    is BubbleState.Recording -> BubblePhase.RECORDING
    is BubbleState.Processing -> BubblePhase.PROCESSING
    is BubbleState.Inserted -> BubblePhase.INSERTED
    is BubbleState.Error -> BubblePhase.ERROR
}

/** Root overlay surface rendering the current BubbleState inside WindowManager. */
@Composable
fun FloatingBubbleOverlay(
    state: BubbleState,
    dockedLeft: Boolean,
    callbacks: BubbleCallbacks,
    modifier: Modifier = Modifier,
) {
    val latestState by rememberUpdatedState(state)
    val phase = state.toPhase()
    val latestPhase by rememberUpdatedState(phase)

    LinearTheme {
        Box(
            modifier = modifier.pointerInput(dockedLeft) {
                handleOrbGestures(
                    dockedLeft = dockedLeft,
                    isOrbIdle = { latestPhase == BubblePhase.IDLE },
                    callbacks = callbacks,
                )
            },
        ) {
            AnimatedContent(
                targetState = phase,
                label = "bubble_phase",
            ) { targetPhase ->
                when (targetPhase) {
                    BubblePhase.HIDDEN -> Box(modifier = Modifier.size(1.dp))
                    BubblePhase.IDLE -> {
                        val idle = latestState as? BubbleState.DockedIdle
                        DockedBubbleOrb(
                            activeStyleName = idle?.activeStyleName ?: "Clean",
                            isShrunk = idle?.isShrunk == true,
                        )
                    }
                    BubblePhase.QUICK_MENU -> {
                        val menu = latestState as? BubbleState.QuickMenu
                        if (menu != null) QuickMenuBar(state = menu, callbacks = callbacks)
                    }
                    BubblePhase.RECORDING -> {
                        val rec = latestState as? BubbleState.Recording
                        if (rec != null) {
                            RecordingPill(
                                state = rec,
                                onCancel = callbacks.onCancelRecording,
                                onDone = callbacks.onFinishRecording,
                            )
                        }
                    }
                    BubblePhase.PROCESSING -> {
                        val proc = latestState as? BubbleState.Processing
                        ProcessingPill(stageLabel = proc?.stage?.label ?: "Transcribing...")
                    }
                    BubblePhase.INSERTED -> {
                        val ins = latestState as? BubbleState.Inserted
                        if (ins != null) InsertedChip(state = ins, onUndo = callbacks.onUndo)
                    }
                    BubblePhase.ERROR -> {
                        val err = latestState as? BubbleState.Error
                        ErrorChip(message = err?.message ?: "Dictation failed")
                    }
                }
            }
        }
    }
}

@Composable
private fun DockedBubbleOrb(
    activeStyleName: String,
    isShrunk: Boolean,
    modifier: Modifier = Modifier,
) {
    val targetSize by animateDpAsState(
        targetValue = if (isShrunk) 32.dp else Dimens.bubbleOrbSize,
        animationSpec = tween(durationMillis = 200),
        label = "orb_size",
    )
    val logoSize by animateDpAsState(
        targetValue = if (isShrunk) 16.dp else 24.dp,
        animationSpec = tween(durationMillis = 200),
        label = "orb_logo",
    )
    Surface(
        modifier = modifier
            .size(targetSize)
            .alpha(if (isShrunk) 0.86f else 1f)
            .semantics { contentDescription = "Koe voice bubble ($activeStyleName)" },
        shape = CircleShape,
        color = LinearColors.Surface1,
        border = BorderStroke(
            width = if (isShrunk) Dimens.hairline else 1.5.dp,
            color = if (isShrunk) LinearColors.HairlineStrong else LinearColors.Primary,
        ),
    ) {
        Box(contentAlignment = Alignment.Center) {
            KoeLogoMark(size = logoSize)
        }
    }
}

@Composable
private fun QuickMenuBar(
    state: BubbleState.QuickMenu,
    callbacks: BubbleCallbacks,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = LinearColors.Surface1,
        border = BorderStroke(Dimens.hairline, LinearColors.HairlineStrong),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.xs, vertical = Dimens.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xxs),
        ) {
            QuickMenuAction(Icons.Rounded.AutoAwesome, state.activeStyleName, callbacks.onCycleStyle)
            QuickMenuAction(Icons.Rounded.Language, state.activeLanguageLabel, callbacks.onCycleLanguage)
            if (state.canUndo) {
                QuickMenuAction(Icons.AutoMirrored.Rounded.Undo, "Undo", callbacks.onUndo)
            }
            QuickMenuAction(Icons.AutoMirrored.Rounded.OpenInNew, "Open", callbacks.onOpenKoe)
            QuickMenuAction(Icons.Rounded.Pause, "Pause", callbacks.onPauseBubble)
            IconButton(onClick = callbacks.onDismissQuickMenu, modifier = Modifier.size(34.dp)) {
                Icon(
                    imageVector = Icons.Rounded.Close,
                    contentDescription = "Close quick menu",
                    tint = LinearColors.InkSubtle,
                    modifier = Modifier.size(16.dp),
                )
            }
        }
    }
}

@Composable
private fun QuickMenuAction(
    icon: ImageVector,
    label: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .heightIn(min = 34.dp)
            .clip(RoundedCornerShape(999.dp))
            .background(LinearColors.Surface2)
            .clickable(onClick = onClick)
            .padding(horizontal = Dimens.xs, vertical = Dimens.xxs),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(Dimens.xxs),
    ) {
        Icon(icon, contentDescription = null, tint = LinearColors.Ink, modifier = Modifier.size(14.dp))
        Text(text = label, style = MaterialTheme.typography.bodySmall, color = LinearColors.Ink)
    }
}

@Composable
private fun RecordingPill(
    state: BubbleState.Recording,
    onCancel: () -> Unit,
    onDone: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val totalSeconds = state.elapsedMs / 1000L
    val timerText = "%d:%02d".format(totalSeconds / 60L, totalSeconds % 60L)

    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = LinearColors.Surface1,
        border = BorderStroke(1.5.dp, LinearColors.Primary),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.xs, vertical = Dimens.xxs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            IconButton(onClick = onCancel, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Close, contentDescription = "Cancel recording", tint = LinearColors.InkSubtle)
            }
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                LiveWaveformBars(amplitude = state.amplitude, modifier = Modifier.width(96.dp))
                Row(
                    horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(text = timerText, style = LinearMonoStyle, color = LinearColors.InkMuted)
                    LinearStatusBadge(
                        text = state.activeLanguageLabel,
                        accentColor = LinearColors.PrimaryHover,
                    )
                    if (state.isCommandMode) {
                        LinearStatusBadge(
                            text = "CMD ${state.selectedCharCount}c",
                            accentColor = LinearColors.PrimaryHover,
                        )
                    }
                }
            }
            IconButton(onClick = onDone, modifier = Modifier.size(40.dp)) {
                Icon(Icons.Rounded.Check, contentDescription = "Finish dictation", tint = LinearColors.Success)
            }
        }
    }
}

@Composable
private fun ProcessingPill(
    stageLabel: String,
    modifier: Modifier = Modifier,
) {
    val pulse = rememberInfiniteTransition(label = "proc_pulse")
    val alpha by pulse.animateFloat(
        initialValue = 0.6f,
        targetValue = 1f,
        animationSpec = infiniteRepeatable(tween(550), RepeatMode.Reverse),
        label = "proc_alpha",
    )
    Surface(
        modifier = modifier.alpha(alpha),
        shape = RoundedCornerShape(999.dp),
        color = LinearColors.Surface1,
        border = BorderStroke(1.5.dp, LinearColors.Primary),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.md, vertical = Dimens.sm),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            KoeLogoMark(size = 16.dp)
            Text(text = stageLabel, style = MaterialTheme.typography.bodySmall, color = LinearColors.Ink)
        }
    }
}

@Composable
private fun InsertedChip(
    state: BubbleState.Inserted,
    onUndo: () -> Unit,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = LinearColors.Surface1,
        border = BorderStroke(Dimens.hairline, LinearColors.Success),
    ) {
        Row(
            modifier = Modifier.padding(horizontal = Dimens.sm, vertical = Dimens.xs),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(Dimens.xs),
        ) {
            Text(
                text = "Inserted · ${state.wordCount} words",
                style = MaterialTheme.typography.bodySmall,
                color = LinearColors.Ink,
            )
            if (state.canUndo) {
                Text(
                    text = "Undo",
                    style = MaterialTheme.typography.labelLarge,
                    color = LinearColors.PrimaryHover,
                    modifier = Modifier
                        .clip(RoundedCornerShape(Dimens.radiusSm))
                        .clickable(onClick = onUndo)
                        .padding(horizontal = Dimens.xs, vertical = 2.dp),
                )
            }
        }
    }
}

@Composable
private fun ErrorChip(
    message: String,
    modifier: Modifier = Modifier,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = LinearColors.Surface1,
        border = BorderStroke(Dimens.hairline, LinearColors.Error),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodySmall,
            color = LinearColors.Error,
            modifier = Modifier.padding(horizontal = Dimens.md, vertical = Dimens.xs),
        )
    }
}
