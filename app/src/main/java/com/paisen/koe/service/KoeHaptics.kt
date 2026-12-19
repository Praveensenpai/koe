package com.paisen.koe.service

import android.content.Context
import android.os.Build
import android.os.VibrationEffect
import android.os.Vibrator
import android.os.VibratorManager
import androidx.core.content.ContextCompat
import com.paisen.koe.data.repository.KoeRepository
import com.paisen.koe.domain.model.BubbleState
import com.paisen.koe.domain.provider.GroqCatalog

/** Triggers subtle short haptic feedback for bubble state transitions. */
internal fun triggerBubbleHaptic(context: Context) {
    val vibrator = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
        (context.getSystemService(Context.VIBRATOR_MANAGER_SERVICE) as? VibratorManager)?.defaultVibrator
    } else {
        ContextCompat.getSystemService(context, Vibrator::class.java)
    }
    vibrator?.vibrate(VibrationEffect.createOneShot(18L, VibrationEffect.DEFAULT_AMPLITUDE))
}

internal suspend fun buildQuickMenuState(repository: KoeRepository): BubbleState.QuickMenu {
    val settings = repository.currentSettings()
    val styles = repository.currentStyles()
    val styleName = styles.firstOrNull { it.id == settings.activeStyleId }?.name ?: "Clean"
    return BubbleState.QuickMenu(
        activeStyleName = styleName,
        activeLanguageLabel = GroqCatalog.formatLanguageBadge(settings.selectedLanguages),
        canUndo = AccessibilityNodeBridge.snapshot.value.canUndo,
    )
}

internal suspend fun cycleBubbleStyle(repository: KoeRepository): BubbleState.QuickMenu? {
    val settings = repository.currentSettings()
    val styles = repository.currentStyles()
    if (styles.isEmpty()) return null
    val idx = styles.indexOfFirst { it.id == settings.activeStyleId }
    val next = styles[(idx + 1) % styles.size]
    repository.setActiveStyle(next.id)
    return BubbleState.QuickMenu(
        activeStyleName = next.name,
        activeLanguageLabel = GroqCatalog.formatLanguageBadge(settings.selectedLanguages),
        canUndo = AccessibilityNodeBridge.snapshot.value.canUndo,
    )
}

internal suspend fun cycleBubbleLanguage(repository: KoeRepository): BubbleState.QuickMenu {
    val settings = repository.currentSettings()
    val presets = listOf(
        setOf("auto"),
        setOf("auto", "hinglish"),
        setOf("auto", "kanglish"),
        setOf("auto", "hinglish", "kanglish"),
        setOf("en"),
    )
    val idx = presets.indexOf(settings.selectedLanguages)
    val nextSet = presets[(idx + 1) % presets.size]
    repository.setSelectedLanguages(nextSet)
    val styles = repository.currentStyles()
    val styleName = styles.firstOrNull { it.id == settings.activeStyleId }?.name ?: "Clean"
    return BubbleState.QuickMenu(
        activeStyleName = styleName,
        activeLanguageLabel = GroqCatalog.formatLanguageBadge(nextSet),
        canUndo = AccessibilityNodeBridge.snapshot.value.canUndo,
    )
}
