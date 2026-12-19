package com.paisen.koe.domain.provider

import com.paisen.koe.domain.model.AppStyleMapping
import com.paisen.koe.domain.model.StylePreset
import kotlinx.collections.immutable.ImmutableSet
import kotlinx.collections.immutable.persistentSetOf
import kotlinx.collections.immutable.toImmutableSet

/** Available Groq models, language choices, and built-in style presets. */
object GroqCatalog {
    const val BASE_URL = "https://api.groq.com/openai/v1"
    const val DEFAULT_STT_MODEL = "whisper-large-v3"
    const val DEFAULT_CLEANUP_MODEL = "openai/gpt-oss-120b"

    val sttModels: List<ModelOption> = listOf(
        ModelOption(
            id = "whisper-large-v3",
            label = "Whisper Large v3",
            hint = "Maximum accuracy multilingual Whisper",
        ),
    )

    val cleanupModels: List<ModelOption> = listOf(
        ModelOption(
            id = "openai/gpt-oss-120b",
            label = "GPT-OSS 120B",
            hint = "Default flagship cleanup & transliteration",
        ),
        ModelOption(
            id = "openai/gpt-oss-20b",
            label = "GPT-OSS 20B",
            hint = "Fast low-latency cleanup",
        ),
    )

    val validCleanupModelIds: Set<String> = cleanupModels.map { it.id }.toSet()
    val validSttModelIds: Set<String> = sttModels.map { it.id }.toSet()

    val languages: List<LanguageOption> = listOf(
        LanguageOption("auto", "Auto (100+ languages)", "Auto"),
        LanguageOption("en", "English", "EN"),
        LanguageOption("hinglish", "Hinglish (Hindi in Roman letters)", "Hinglish"),
        LanguageOption("kanglish", "Kanglish (Kannada in Roman letters)", "Kanglish"),
        LanguageOption("hi", "Hindi (Devanagari script)", "Hindi"),
        LanguageOption("kn", "Kannada (Kannada script)", "Kannada"),
        LanguageOption("ta", "Tamil", "Tamil"),
        LanguageOption("te", "Telugu", "Telugu"),
        LanguageOption("ml", "Malayalam", "Malayalam"),
        LanguageOption("mr", "Marathi", "Marathi"),
        LanguageOption("es", "Spanish", "ES"),
        LanguageOption("fr", "French", "FR"),
        LanguageOption("de", "German", "DE"),
        LanguageOption("ja", "Japanese", "JA"),
        LanguageOption("ko", "Korean", "KO"),
        LanguageOption("zh", "Chinese", "ZH"),
        LanguageOption("ar", "Arabic", "AR"),
    )

    val quickLanguageCodes: List<String> = listOf(
        "auto",
        "en",
        "hinglish",
        "kanglish",
        "hi",
        "kn",
    )

    fun languageShortLabel(code: String): String {
        return languages.firstOrNull { it.code == code }?.shortLabel ?: code.uppercase()
    }

    fun languageFullLabel(code: String): String {
        return languages.firstOrNull { it.code == code }?.label ?: code
    }

    /** Toggles a language/script code while enforcing Hinglish<->Hindi and Kanglish<->Kannada pairs. */
    fun toggleLanguageSelection(current: Set<String>, code: String): ImmutableSet<String> {
        val mutable = current.toMutableSet()
        if (code in mutable) {
            if (mutable.size > 1) mutable.remove(code)
            return mutable.toImmutableSet()
        }
        when (code) {
            "hinglish" -> mutable.remove("hi")
            "hi" -> mutable.remove("hinglish")
            "kanglish" -> mutable.remove("kn")
            "kn" -> mutable.remove("kanglish")
        }
        mutable.add(code)
        return mutable.ifEmpty { persistentSetOf("auto") }.toImmutableSet()
    }

    fun formatLanguageBadge(codes: Set<String>): String {
        if (codes.isEmpty()) return "Auto"
        val ordered = orderedSelection(codes)
        return when (ordered.size) {
            1 -> languageShortLabel(ordered.first())
            2 -> ordered.joinToString(" · ") { languageShortLabel(it) }
            else -> "${languageShortLabel(ordered.first())} +${ordered.size - 1}"
        }
    }

    fun formatLanguageList(codes: Set<String>): String {
        if (codes.isEmpty()) return languageFullLabel("auto")
        return orderedSelection(codes).joinToString(", ") { languageShortLabel(it) }
    }

    private fun orderedSelection(codes: Set<String>): List<String> {
        val knownOrder = languages.mapIndexed { index, option -> option.code to index }.toMap()
        return codes.sortedBy { knownOrder[it] ?: Int.MAX_VALUE }
    }

    val builtInStyles: List<StylePreset> = listOf(
        StylePreset(
            id = "clean",
            name = "Clean",
            instructions = "Fix punctuation, capitalization, self-corrections, and spoken lists while preserving the speaker's exact meaning and phrasing.",
            isBuiltIn = true,
            isEditable = false,
        ),
        StylePreset(
            id = "raw",
            name = "Raw",
            instructions = "Minimal deterministic cleanup only; do not rewrite wording.",
            isBuiltIn = true,
            isEditable = false,
        ),
        StylePreset(
            id = "casual",
            name = "Casual",
            instructions = "Natural conversational messaging tone. Keep sentences concise and relaxed without formal sign-offs.",
            isBuiltIn = true,
            isEditable = false,
        ),
        StylePreset(
            id = "email",
            name = "Email",
            instructions = "Polished professional email prose with clean paragraph breaks and clear action items.",
            isBuiltIn = true,
            isEditable = false,
        ),
        StylePreset(
            id = "code",
            name = "Code / Prompt",
            instructions = "Technical precision for coding prompts and specs. Preserve identifiers, file paths, flags, and commands verbatim.",
            isBuiltIn = true,
            isEditable = false,
        ),
    )

    val suggestedAppMappings: List<AppStyleMapping> = listOf(
        AppStyleMapping("com.whatsapp", "WhatsApp", "casual"),
        AppStyleMapping("com.google.android.gm", "Gmail", "email"),
        AppStyleMapping("com.openai.chatgpt", "ChatGPT", "code"),
        AppStyleMapping("com.anthropic.claude", "Claude", "code"),
    )
}

/** Selectable model metadata displayed in Settings. */
data class ModelOption(
    val id: String,
    val label: String,
    val hint: String,
)

/** Selectable transcription language and script option. */
data class LanguageOption(
    val code: String,
    val label: String,
    val shortLabel: String,
)
