package com.paisen.koe.service

import android.accessibilityservice.AccessibilityService
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.os.Build
import android.os.Bundle
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import kotlinx.coroutines.delay

/** Tracks focused editable fields, captures Command Mode selections, and injects dictated text. */
class KoeAccessibilityService : AccessibilityService() {

    private var lastFocusedNode: AccessibilityNodeInfo? = null
    private var lastPackage: String? = null
    private var lastUndoRecord: UndoRecord? = null

    override fun onServiceConnected() {
        super.onServiceConnected()
        AccessibilityNodeBridge.attach(this)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent?) {
        event ?: return
        val eventPackage = event.packageName?.toString()
        if (eventPackage == packageName) return
        if (!eventPackage.isNullOrBlank()) {
            lastPackage = eventPackage
        }

        val candidate = resolveEditableNode(event)
        if (candidate != null) {
            lastFocusedNode = candidate
            val selected = extractSelectedText(candidate)
            val pkg = candidate.packageName?.toString() ?: lastPackage
            AccessibilityNodeBridge.updateSnapshot { current ->
                current.copy(
                    serviceConnected = true,
                    hasFocusedEditable = true,
                    foregroundPackage = pkg,
                    foregroundAppLabel = resolveAppLabel(pkg),
                    selectedText = selected,
                    canUndo = lastUndoRecord != null,
                )
            }
        } else if (event.eventType == AccessibilityEvent.TYPE_WINDOW_STATE_CHANGED) {
            val inputFocus = findFreshEditableNode()
            val isEditable = inputFocus != null && inputFocus.isEditable
            if (!isEditable) {
                lastFocusedNode = null
            }
            val pkg = eventPackage ?: lastPackage
            AccessibilityNodeBridge.updateSnapshot { current ->
                current.copy(
                    serviceConnected = true,
                    hasFocusedEditable = isEditable,
                    foregroundPackage = pkg,
                    foregroundAppLabel = resolveAppLabel(pkg),
                    selectedText = if (isEditable) extractSelectedText(inputFocus) else null,
                    canUndo = lastUndoRecord != null,
                )
            }
        }
    }

    override fun onInterrupt() {
        // Required override; nothing stateful to tear down mid-interrupt.
    }

    override fun onDestroy() {
        lastFocusedNode = null
        AccessibilityNodeBridge.detach(this)
        super.onDestroy()
    }

    /** Reads the currently focused node's highlighted selection before dictation starts. */
    fun captureCommandSelection(): CommandSelectionContext {
        val node = findFreshEditableNode()
        val pkg = node?.packageName?.toString() ?: lastPackage
        val selected = extractSelectedText(node)
        return CommandSelectionContext(
            packageName = pkg,
            appLabel = resolveAppLabel(pkg),
            selectedText = selected,
        )
    }

    /** Inserts dictated output at cursor via clipboard paste with ACTION_SET_TEXT fallback. */
    suspend fun insertAtFocusedCursor(text: String): Boolean {
        val node = findFreshEditableNode() ?: return false
        val previousText = node.text?.toString().orEmpty()
        val selStart = node.textSelectionStart.coerceAtLeast(0).coerceAtMost(previousText.length)
        val selEnd = node.textSelectionEnd.coerceAtLeast(selStart).coerceAtMost(previousText.length)

        val pasted = pasteViaClipboard(node, text)
        val inserted = if (pasted) true else setTextSplice(node, previousText, selStart, selEnd, text)
        if (inserted) {
            lastUndoRecord = UndoRecord(
                previousText = previousText,
                insertedStart = selStart,
                insertedLength = text.length,
                replacedLength = selEnd - selStart,
                originalSelectionStart = selStart,
                originalSelectionEnd = selEnd,
            )
            AccessibilityNodeBridge.updateSnapshot { it.copy(canUndo = true) }
        }
        return inserted
    }

    /** Reverts only the last inserted dictation span using ACTION_SET_TEXT. */
    fun undoLastInsertion(): Boolean {
        val record = lastUndoRecord ?: return false
        val node = findFreshEditableNode() ?: return false
        val currentText = node.text?.toString().orEmpty()
        val restored = buildUndoText(currentText, record)
        val applied = applyNodeText(node, restored, record.originalSelectionStart, record.originalSelectionEnd)
        if (applied) {
            lastUndoRecord = null
            AccessibilityNodeBridge.updateSnapshot { it.copy(canUndo = false) }
        }
        return applied
    }

    private suspend fun pasteViaClipboard(node: AccessibilityNodeInfo, text: String): Boolean {
        val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as? ClipboardManager
            ?: return false
        val previousClip = runCatching { clipboard.primaryClip }.getOrNull()
        clipboard.setPrimaryClip(ClipData.newPlainText("Koe", text))
        val pasted = node.performAction(AccessibilityNodeInfo.ACTION_PASTE)
        delay(CLIPBOARD_RESTORE_DELAY_MS)
        restoreClipboard(clipboard, previousClip)
        return pasted
    }

    private fun restoreClipboard(clipboard: ClipboardManager, previousClip: ClipData?) {
        runCatching {
            if (previousClip != null) {
                clipboard.setPrimaryClip(previousClip)
            } else if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
                clipboard.clearPrimaryClip()
            }
        }
    }

    private fun setTextSplice(
        node: AccessibilityNodeInfo,
        previousText: String,
        selStart: Int,
        selEnd: Int,
        insertion: String,
    ): Boolean {
        val updated = buildString {
            append(previousText.substring(0, selStart))
            append(insertion)
            append(previousText.substring(selEnd))
        }
        val cursorPos = selStart + insertion.length
        return applyNodeText(node, updated, cursorPos, cursorPos)
    }

    private fun applyNodeText(
        node: AccessibilityNodeInfo,
        text: String,
        selStart: Int,
        selEnd: Int,
    ): Boolean {
        val args = Bundle().apply {
            putCharSequence(AccessibilityNodeInfo.ACTION_ARGUMENT_SET_TEXT_CHARSEQUENCE, text)
        }
        val textApplied = node.performAction(AccessibilityNodeInfo.ACTION_SET_TEXT, args)
        if (!textApplied) return false

        val selArgs = Bundle().apply {
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_START_INT, selStart)
            putInt(AccessibilityNodeInfo.ACTION_ARGUMENT_SELECTION_END_INT, selEnd)
        }
        node.performAction(AccessibilityNodeInfo.ACTION_SET_SELECTION, selArgs)
        return true
    }

    private fun buildUndoText(currentText: String, record: UndoRecord): String {
        val start = record.insertedStart.coerceIn(0, currentText.length)
        val end = (record.insertedStart + record.insertedLength).coerceIn(start, currentText.length)
        if (record.replacedLength == 0 && end > start) {
            return currentText.removeRange(start, end)
        }
        return record.previousText
    }

    private fun findFreshEditableNode(): AccessibilityNodeInfo? {
        val rootInput = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        if (rootInput != null && rootInput.isEditable) {
            lastFocusedNode = rootInput
            return rootInput
        }
        val windowInput = windows.asSequence()
            .mapNotNull { it.root?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT) }
            .firstOrNull { it.isEditable }
        if (windowInput != null) {
            lastFocusedNode = windowInput
            return windowInput
        }
        val cached = lastFocusedNode ?: return null
        return if (cached.refresh() && cached.isEditable) cached else null
    }

    private fun resolveEditableNode(event: AccessibilityEvent): AccessibilityNodeInfo? {
        val source = event.source
        if (source != null && source.isEditable && source.isFocused) {
            return source
        }
        val rootInput = rootInActiveWindow?.findFocus(AccessibilityNodeInfo.FOCUS_INPUT)
        return if (rootInput != null && rootInput.isEditable) rootInput else null
    }

    private fun extractSelectedText(node: AccessibilityNodeInfo?): String? {
        node ?: return null
        val fullText = node.text?.toString() ?: return null
        val start = node.textSelectionStart
        val end = node.textSelectionEnd
        if (start < 0 || end <= start || end > fullText.length) return null
        return fullText.substring(start, end).takeIf { it.isNotBlank() }
    }

    private fun resolveAppLabel(pkg: String?): String? {
        if (pkg.isNullOrBlank()) return null
        return runCatching {
            val appInfo = packageManager.getApplicationInfo(pkg, 0)
            packageManager.getApplicationLabel(appInfo).toString()
        }.getOrNull()
    }

    private data class UndoRecord(
        val previousText: String,
        val insertedStart: Int,
        val insertedLength: Int,
        val replacedLength: Int,
        val originalSelectionStart: Int,
        val originalSelectionEnd: Int,
    )

    private companion object {
        const val CLIPBOARD_RESTORE_DELAY_MS = 400L
    }
}
