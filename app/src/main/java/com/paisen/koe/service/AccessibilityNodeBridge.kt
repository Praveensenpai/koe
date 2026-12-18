package com.paisen.koe.service

import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Snapshot of the currently focused editable field across apps. */
data class AccessibilitySnapshot(
    val serviceConnected: Boolean = false,
    val hasFocusedEditable: Boolean = false,
    val foregroundPackage: String? = null,
    val foregroundAppLabel: String? = null,
    val selectedText: String? = null,
    val canUndo: Boolean = false,
)

/** Captures selection bounds before starting dictation so Command Mode can rewrite in place. */
data class CommandSelectionContext(
    val packageName: String?,
    val appLabel: String?,
    val selectedText: String?,
)

/** Coordinates KoeAccessibilityService with KoeForegroundService without leaking Binder refs. */
object AccessibilityNodeBridge {
    private val _snapshot = MutableStateFlow(AccessibilitySnapshot())
    val snapshot: StateFlow<AccessibilitySnapshot> = _snapshot.asStateFlow()

    @Volatile
    private var activeService: KoeAccessibilityService? = null

    fun attach(service: KoeAccessibilityService) {
        activeService = service
        updateSnapshot { it.copy(serviceConnected = true) }
    }

    fun detach(service: KoeAccessibilityService) {
        if (activeService === service) {
            activeService = null
            _snapshot.value = AccessibilitySnapshot()
        }
    }

    fun updateSnapshot(transform: (AccessibilitySnapshot) -> AccessibilitySnapshot) {
        _snapshot.value = transform(_snapshot.value)
    }

    fun capturePreRecordingContext(): CommandSelectionContext {
        return activeService?.captureCommandSelection()
            ?: CommandSelectionContext(
                packageName = _snapshot.value.foregroundPackage,
                appLabel = _snapshot.value.foregroundAppLabel,
                selectedText = null,
            )
    }

    suspend fun insertText(text: String): Boolean {
        return activeService?.insertAtFocusedCursor(text) ?: false
    }

    fun undoLastInsertion(): Boolean {
        return activeService?.undoLastInsertion() ?: false
    }
}
