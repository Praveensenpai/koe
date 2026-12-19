package com.paisen.koe.service

import androidx.compose.foundation.gestures.awaitEachGesture
import androidx.compose.foundation.gestures.awaitFirstDown
import androidx.compose.ui.input.pointer.PointerInputScope
import androidx.compose.ui.input.pointer.positionChange
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlin.math.abs

/** Callbacks emitted from the floating bubble overlay to KoeForegroundService. */
data class BubbleCallbacks(
    val onTapHandsFree: () -> Unit,
    val onPushToTalkStart: () -> Unit,
    val onPushToTalkRelease: () -> Unit,
    val onCancelRecording: () -> Unit,
    val onFinishRecording: () -> Unit,
    val onDragMove: (dx: Float, dy: Float) -> Unit,
    val onDragEnd: () -> Unit,
    val onSwipeInward: () -> Unit,
    val onCycleStyle: () -> Unit,
    val onCycleLanguage: () -> Unit,
    val onUndo: () -> Unit,
    val onOpenKoe: () -> Unit,
    val onPauseBubble: () -> Unit,
    val onDismissQuickMenu: () -> Unit,
)

internal suspend fun PointerInputScope.handleOrbGestures(
    dockedLeft: Boolean,
    isOrbIdle: () -> Boolean,
    callbacks: BubbleCallbacks,
) = coroutineScope {
    awaitEachGesture {
        val down = awaitFirstDown(requireUnconsumed = false)
        if (!isOrbIdle()) return@awaitEachGesture

        var totalDx = 0f
        var totalDy = 0f
        var dragging = false
        var pttActive = false
        val holdJob = launch {
            delay(240L)
            if (!dragging) {
                pttActive = true
                callbacks.onPushToTalkStart()
            }
        }

        while (true) {
            val event = awaitPointerEvent()
            val change = event.changes.firstOrNull { it.id == down.id } ?: break
            if (!change.pressed) {
                holdJob.cancel()
                dispatchOrbRelease(pttActive, dragging, dockedLeft, totalDx, totalDy, callbacks)
                break
            }
            val delta = change.positionChange()
            totalDx += delta.x
            totalDy += delta.y
            if (!pttActive && (abs(totalDx) > 12f || abs(totalDy) > 12f)) {
                dragging = true
                holdJob.cancel()
                callbacks.onDragMove(delta.x, delta.y)
            }
            if (dragging || pttActive) change.consume()
        }
    }
}

private fun dispatchOrbRelease(
    pttActive: Boolean,
    dragging: Boolean,
    dockedLeft: Boolean,
    totalDx: Float,
    totalDy: Float,
    callbacks: BubbleCallbacks,
) {
    when {
        pttActive -> callbacks.onPushToTalkRelease()
        dragging -> {
            val inwardSwipe = if (dockedLeft) totalDx > 56f else totalDx < -56f
            if (inwardSwipe && abs(totalDy) < 42f) {
                callbacks.onSwipeInward()
            } else {
                callbacks.onDragEnd()
            }
        }
        else -> callbacks.onTapHandsFree()
    }
}
