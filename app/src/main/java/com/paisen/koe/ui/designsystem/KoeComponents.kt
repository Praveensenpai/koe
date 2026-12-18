package com.paisen.koe.ui.designsystem

import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlinx.collections.immutable.ImmutableList

/** Charcoal surface card with 1.dp hairline border matching DESIGN.md. */
@Composable
fun LinearCard(
    modifier: Modifier = Modifier,
    containerColor: Color = LinearColors.Surface1,
    borderColor: Color = LinearColors.Hairline,
    contentPadding: PaddingValues = PaddingValues(Dimens.md),
    content: @Composable ColumnScope.() -> Unit,
) {
    Surface(
        modifier = modifier.fillMaxWidth(),
        shape = RoundedCornerShape(Dimens.radiusLg),
        color = containerColor,
        border = BorderStroke(Dimens.hairline, borderColor),
    ) {
        Column(
            modifier = Modifier.padding(contentPadding),
            content = content,
        )
    }
}

/** Primary lavender-blue action button with 8.dp corners and 48.dp touch height. */
@Composable
fun LinearPrimaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = Dimens.touchTarget),
        shape = RoundedCornerShape(Dimens.radiusMd),
        contentPadding = PaddingValues(horizontal = Dimens.md, vertical = Dimens.xs),
        colors = ButtonDefaults.buttonColors(
            containerColor = LinearColors.Primary,
            contentColor = LinearColors.OnPrimary,
            disabledContainerColor = LinearColors.Surface3,
            disabledContentColor = LinearColors.InkTertiary,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Secondary charcoal button with 1.dp hairline border. */
@Composable
fun LinearSecondaryButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
) {
    OutlinedButton(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier.heightIn(min = Dimens.touchTarget),
        shape = RoundedCornerShape(Dimens.radiusMd),
        border = BorderStroke(Dimens.hairline, LinearColors.HairlineStrong),
        contentPadding = PaddingValues(horizontal = Dimens.md, vertical = Dimens.xs),
        colors = ButtonDefaults.outlinedButtonColors(
            containerColor = LinearColors.Surface1,
            contentColor = LinearColors.Ink,
            disabledContentColor = LinearColors.InkTertiary,
        ),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelLarge,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Segmented pill toggle styled after Linear pricing tabs. */
@Composable
fun LinearSegmentedControl(
    options: ImmutableList<String>,
    selectedIndex: Int,
    onSelect: (Int) -> Unit,
    modifier: Modifier = Modifier,
) {
    Row(
        modifier = modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(Dimens.radiusLg))
            .background(LinearColors.Surface1)
            .border(Dimens.hairline, LinearColors.Hairline, RoundedCornerShape(Dimens.radiusLg))
            .padding(Dimens.xxs),
        horizontalArrangement = Arrangement.spacedBy(Dimens.xxs),
    ) {
        options.forEachIndexed { index, label ->
            val selected = index == selectedIndex
            SegmentedTabItem(
                label = label,
                selected = selected,
                onClick = { onSelect(index) },
                modifier = Modifier.weight(1f),
            )
        }
    }
}

@Composable
private fun SegmentedTabItem(
    label: String,
    selected: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val bg = if (selected) LinearColors.Surface2 else Color.Transparent
    val textColor = if (selected) LinearColors.Ink else LinearColors.InkSubtle
    Box(
        modifier = modifier
            .heightIn(min = 40.dp)
            .clip(RoundedCornerShape(Dimens.radiusMd))
            .background(bg)
            .clickable(role = Role.Tab, onClick = onClick)
            .padding(horizontal = Dimens.sm, vertical = Dimens.xs),
        contentAlignment = Alignment.Center,
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.labelLarge,
            color = textColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
        )
    }
}

/** Small rounded status pill using surface-2 background and muted ink. */
@Composable
fun LinearStatusBadge(
    text: String,
    modifier: Modifier = Modifier,
    accentColor: Color = LinearColors.InkMuted,
    backgroundColor: Color = LinearColors.Surface2,
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(999.dp),
        color = backgroundColor,
        border = BorderStroke(Dimens.hairline, LinearColors.Hairline),
    ) {
        Text(
            text = text,
            style = MaterialTheme.typography.bodySmall,
            color = accentColor,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.padding(horizontal = Dimens.xs, vertical = 2.dp),
        )
    }
}

/** Crisp 3-bar Koe waveform mark matching the app launcher icon. */
@Composable
fun KoeLogoMark(
    modifier: Modifier = Modifier,
    size: Dp = 44.dp,
) {
    Canvas(modifier = modifier.size(size)) {
        val barWidth = this.size.width * 0.16f
        val radius = CornerRadius(barWidth / 2f, barWidth / 2f)
        val centerY = this.size.height / 2f

        val leftHeight = this.size.height * 0.42f
        val midHeight = this.size.height * 0.78f
        val rightHeight = this.size.height * 0.56f

        drawRoundRect(
            color = LinearColors.Primary,
            topLeft = Offset(this.size.width * 0.16f, centerY - leftHeight / 2f),
            size = Size(barWidth, leftHeight),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = LinearColors.Ink,
            topLeft = Offset(this.size.width * 0.42f, centerY - midHeight / 2f),
            size = Size(barWidth, midHeight),
            cornerRadius = radius,
        )
        drawRoundRect(
            color = LinearColors.PrimaryHover,
            topLeft = Offset(this.size.width * 0.68f, centerY - rightHeight / 2f),
            size = Size(barWidth, rightHeight),
            cornerRadius = radius,
        )
    }
}

/** Reactive live audio amplitude waveform bars driven by RMS float in [0f, 1f]. */
@Composable
fun LiveWaveformBars(
    amplitude: Float,
    modifier: Modifier = Modifier,
    barColor: Color = LinearColors.PrimaryHover,
) {
    val smoothed by animateFloatAsState(
        targetValue = amplitude.coerceIn(0.08f, 1f),
        animationSpec = tween(durationMillis = 75),
        label = "waveform_amp",
    )
    Canvas(
        modifier = modifier
            .height(22.dp)
            .fillMaxWidth(),
    ) {
        val barCount = 9
        val spacing = size.width / (barCount * 2f - 1f)
        val weights = floatArrayOf(0.35f, 0.55f, 0.78f, 0.92f, 1.0f, 0.88f, 0.72f, 0.52f, 0.38f)
        for (i in 0 until barCount) {
            val h = (size.height * (0.2f + 0.8f * smoothed * weights[i])).coerceIn(4f, size.height)
            val x = i * spacing * 2f
            val y = (size.height - h) / 2f
            drawRoundRect(
                color = barColor,
                topLeft = Offset(x, y),
                size = Size(spacing, h),
                cornerRadius = CornerRadius(spacing / 2f, spacing / 2f),
            )
        }
    }
}
