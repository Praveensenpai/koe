package com.paisen.koe.service

import android.content.Context
import android.graphics.PixelFormat
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.ComposeView
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.lifecycle.setViewTreeViewModelStoreOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.paisen.koe.domain.model.BubbleState
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Manages the WindowManager ComposeView for Koe's floating dictation bubble. */
class FloatingBubbleController(
    private val context: Context,
    private val callbacks: BubbleCallbacks,
    private val onPositionCommitted: (dockLeft: Boolean, yFraction: Float) -> Unit,
) {
    private val windowManager = context.getSystemService(Context.WINDOW_SERVICE) as WindowManager
    private val _state = MutableStateFlow<BubbleState>(BubbleState.Hidden)
    val state: StateFlow<BubbleState> = _state.asStateFlow()

    private val _dockedLeft = MutableStateFlow(false)
    private var edgeSnapEnabled = true
    private var overlayView: ComposeView? = null
    private var lifecycleOwner: OverlayLifecycleOwner? = null
    private var layoutParams: WindowManager.LayoutParams? = null

    fun show(dockLeft: Boolean, yFraction: Float, edgeSnap: Boolean) {
        if (!Settings.canDrawOverlays(context)) return
        _dockedLeft.value = dockLeft
        edgeSnapEnabled = edgeSnap
        if (overlayView != null) return

        val owner = OverlayLifecycleOwner().apply { onCreate() }
        val metrics = context.resources.displayMetrics
        val initialSizePx = (48 * metrics.density).toInt()
        val startX = if (dockLeft) 0 else (metrics.widthPixels - initialSizePx).coerceAtLeast(0)
        val startY = (metrics.heightPixels * yFraction.coerceIn(0.1f, 0.85f)).toInt()

        val params = WindowManager.LayoutParams(
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or
                WindowManager.LayoutParams.FLAG_LAYOUT_IN_SCREEN,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.START
            x = startX
            y = startY
        }

        val view = ComposeView(context).apply {
            setViewTreeLifecycleOwner(owner)
            setViewTreeViewModelStoreOwner(owner)
            setViewTreeSavedStateRegistryOwner(owner)
            addOnLayoutChangeListener { v, _, _, _, _, _, _, _, _ ->
                clampOverlayBounds(v)
            }
            setContent {
                val bubbleState by state.collectAsState()
                val left by _dockedLeft.collectAsState()
                FloatingBubbleOverlay(
                    state = bubbleState,
                    dockedLeft = left,
                    callbacks = callbacks,
                )
            }
        }

        runCatching {
            windowManager.addView(view, params)
            overlayView = view
            lifecycleOwner = owner
            layoutParams = params
        }.onFailure {
            owner.onDestroy()
        }
    }

    fun updateState(newState: BubbleState) {
        _state.value = newState
    }

    fun updateEdgeSnap(enabled: Boolean) {
        edgeSnapEnabled = enabled
    }

    fun repositionForScreen(dockLeft: Boolean, yFraction: Float) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val metrics = context.resources.displayMetrics
        val orbPx = (48 * metrics.density).toInt()
        val widthPx = view.width.takeIf { it > 0 } ?: orbPx
        val maxX = (metrics.widthPixels - widthPx).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - orbPx).coerceAtLeast(0)
        params.x = if (dockLeft) 0 else maxX
        params.y = (metrics.heightPixels * yFraction.coerceIn(0.1f, 0.85f)).toInt().coerceIn(0, maxY)
        _dockedLeft.value = dockLeft
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    fun moveBy(dx: Float, dy: Float) {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val metrics = context.resources.displayMetrics
        val maxX = (metrics.widthPixels - view.width).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - view.height).coerceAtLeast(0)
        params.x = (params.x + dx.toInt()).coerceIn(0, maxX)
        params.y = (params.y + dy.toInt()).coerceIn(0, maxY)
        runCatching { windowManager.updateViewLayout(view, params) }
    }

    fun snapToEdgeAndCommit() {
        val view = overlayView ?: return
        val params = layoutParams ?: return
        val metrics = context.resources.displayMetrics
        val maxX = (metrics.widthPixels - view.width.coerceAtLeast(1)).coerceAtLeast(0)
        val center = params.x + view.width / 2
        val dockLeft = center < metrics.widthPixels / 2
        if (edgeSnapEnabled) {
            params.x = if (dockLeft) 0 else maxX
            runCatching { windowManager.updateViewLayout(view, params) }
        }
        _dockedLeft.value = dockLeft
        val yFraction = params.y.toFloat() / metrics.heightPixels.coerceAtLeast(1).toFloat()
        onPositionCommitted(dockLeft, yFraction.coerceIn(0.1f, 0.85f))
    }

    fun hide() {
        val view = overlayView ?: return
        overlayView = null
        layoutParams = null
        runCatching { windowManager.removeViewImmediate(view) }
        lifecycleOwner?.onDestroy()
        lifecycleOwner = null
        _state.value = BubbleState.Hidden
    }

    private fun clampOverlayBounds(view: android.view.View) {
        val params = layoutParams ?: return
        val metrics = context.resources.displayMetrics
        val marginPx = (8 * metrics.density).toInt()
        val maxX = (metrics.widthPixels - view.width - marginPx).coerceAtLeast(0)
        val maxY = (metrics.heightPixels - view.height).coerceAtLeast(0)
        val targetX = if (!_dockedLeft.value && edgeSnapEnabled) {
            maxX
        } else {
            params.x.coerceIn(0, maxX)
        }
        val targetY = params.y.coerceIn(0, maxY)
        if (targetX != params.x || targetY != params.y) {
            params.x = targetX
            params.y = targetY
            runCatching { windowManager.updateViewLayout(view, params) }
        }
    }
}
