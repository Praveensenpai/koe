package com.paisen.koe.domain.model

import androidx.compose.runtime.Immutable
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.serialization.Serializable

/** Represents a completed dictation stored in history. */
@Immutable
@Serializable
data class DictationEntry(
    val id: Long = 0L,
    val rawText: String,
    val cleanedText: String,
    val finalText: String,
    val appPackage: String?,
    val appLabel: String?,
    val styleId: String,
    val styleName: String,
    val sttMs: Long,
    val llmMs: Long,
    val wordCount: Int,
    val isCommandMode: Boolean,
    val createdAtEpochMs: Long,
)

/** Maps a spoken word or phrase to its exact preferred spelling. */
@Immutable
@Serializable
data class DictEntry(
    val id: Long = 0L,
    val spoken: String,
    val replacement: String,
    val createdAtEpochMs: Long,
)

/** Expands a spoken trigger phrase into a fixed snippet string. */
@Immutable
@Serializable
data class Snippet(
    val id: Long = 0L,
    val trigger: String,
    val expansion: String,
    val createdAtEpochMs: Long,
)

/** Defines a formatting and tone preset applied after transcription. */
@Immutable
@Serializable
data class StylePreset(
    val id: String,
    val name: String,
    val instructions: String,
    val isBuiltIn: Boolean,
    val isEditable: Boolean,
)

/** Associates a foreground app package with an automatic dictation style. */
@Immutable
@Serializable
data class AppStyleMapping(
    val packageName: String,
    val appLabel: String,
    val styleId: String,
)

/** Audio container formats supported by Koe upload pipeline. */
@Serializable
enum class AudioFormat(val extension: String, val mimeType: String, val label: String) {
    WAV("wav", "audio/wav", "WAV (Lossless)"),
    M4A("m4a", "audio/mp4", "M4A (Compact)"),
}

/** Controls when the floating bubble is displayed outside Koe. */
@Serializable
enum class BubbleVisibilityMode(val label: String) {
    ONLY_WHEN_TYPING("Only when typing"),
    ALWAYS_DOCKED("Always docked"),
}

/** Processing stages shown in the floating overlay pill. */
enum class ProcessingStage(val label: String) {
    TRANSCRIBING("Transcribing..."),
    CLEANING("Polishing..."),
}

/** State machine for the floating dictation bubble overlay. */
@Immutable
sealed interface BubbleState {
    data object Hidden : BubbleState

    data class DockedIdle(
        val activeStyleName: String,
        val activeLanguageLabel: String,
        val isShrunk: Boolean = false,
    ) : BubbleState

    data class QuickMenu(
        val activeStyleName: String,
        val activeLanguageLabel: String,
        val canUndo: Boolean,
    ) : BubbleState

    data class Recording(
        val amplitude: Float,
        val elapsedMs: Long,
        val isCommandMode: Boolean,
        val selectedCharCount: Int,
        val isHandsFree: Boolean,
        val activeLanguageLabel: String,
    ) : BubbleState

    data class Processing(val stage: ProcessingStage) : BubbleState
    data class Inserted(val wordCount: Int, val canUndo: Boolean) : BubbleState
    data class Error(val message: String) : BubbleState
}

/** Aggregated dictation usage metrics shown on Home. */
@Immutable
data class HomeStats(
    val totalWords: Int = 0,
    val timeSavedSeconds: Long = 0L,
    val avgLatencyMs: Long = 0L,
    val totalDictations: Int = 0,
)

/** Persisted user configuration values. */
@Immutable
data class UserSettings(
    val onboardingCompleted: Boolean = false,
    val activeStyleId: String = "clean",
    val sttModel: String = "whisper-large-v3",
    val cleanupModel: String = "openai/gpt-oss-120b",
    val selectedLanguages: ImmutableSet<String> = persistentSetOf("auto"),
    val audioFormat: AudioFormat = AudioFormat.WAV,
    val bubbleEnabled: Boolean = false,
    val bubbleVisibilityMode: BubbleVisibilityMode = BubbleVisibilityMode.ONLY_WHEN_TYPING,
    val bubbleShrinkWhenIdle: Boolean = true,
    val bubbleEdgeSnap: Boolean = true,
    val hapticsEnabled: Boolean = true,
    val bubbleDockLeft: Boolean = false,
    val bubbleDockYFraction: Float = 0.45f,
)

/** Portable backup payload for Library import and export. */
@Serializable
data class LibraryBackupPayload(
    val version: Int = 1,
    val exportedAtEpochMs: Long,
    val dictionary: List<DictEntry>,
    val snippets: List<Snippet>,
    val customStyles: List<StylePreset>,
    val appMappings: List<AppStyleMapping>,
)
