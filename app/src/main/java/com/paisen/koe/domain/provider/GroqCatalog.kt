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
    )

    val validCleanupModelIds: Set<String> = cleanupModels.map { it.id }.toSet()
    val validSttModelIds: Set<String> = sttModels.map { it.id }.toSet()

    val languages: List<LanguageOption> = listOf(
        LanguageOption("auto", "Auto (100+ languages)", "Auto"),
        LanguageOption("en", "English", "EN", "Clear English prose."),
        LanguageOption(
            code = "hinglish",
            label = "Hinglish (Hindi in Roman letters)",
            shortLabel = "Hinglish",
            promptHint = "Hinglish in Roman script, yaar, main abhi aa raha hoon.",
            whisperCode = "hi",
            isRomanized = true,
            pairCode = "hi",
            romanExample = "main abhi aa raha hoon",
        ),
        LanguageOption(
            code = "hi",
            label = "Hindi (Devanagari script)",
            shortLabel = "Hindi",
            promptHint = "हिंदी देवनागरी लिपि में, मैं अभी आ रहा हूँ।",
            pairCode = "hinglish",
            nativeScriptName = "Devanagari",
        ),
        LanguageOption(
            code = "kanglish",
            label = "Kanglish (Kannada in Roman letters)",
            shortLabel = "Kanglish",
            promptHint = "Kanglish in Roman script, naanu eega office ge hogtiddini.",
            whisperCode = "kn",
            isRomanized = true,
            pairCode = "kn",
            romanExample = "naanu eega office ge barthini",
        ),
        LanguageOption(
            code = "kn",
            label = "Kannada (Kannada script)",
            shortLabel = "Kannada",
            promptHint = "ಕನ್ನಡ ಲಿಪಿಯಲ್ಲಿ, ನಾನು ಈಗ ಕಚೇರಿಗೆ ಹೋಗುತ್ತಿದ್ದೇನೆ.",
            pairCode = "kanglish",
            nativeScriptName = "Kannada",
        ),
        LanguageOption(
            code = "tanglish",
            label = "Tanglish (Tamil in Roman letters)",
            shortLabel = "Tanglish",
            promptHint = "Tanglish in Roman script, naan ippo varen.",
            whisperCode = "ta",
            isRomanized = true,
            pairCode = "ta",
            romanExample = "naan ippo varen",
        ),
        LanguageOption(
            code = "ta",
            label = "Tamil (Tamil script)",
            shortLabel = "Tamil",
            promptHint = "தமிழ் எழுத்தில், நான் இப்போது வருகிறேன்.",
            pairCode = "tanglish",
            nativeScriptName = "Tamil",
        ),
        LanguageOption(
            code = "tenglish",
            label = "Tenglish (Telugu in Roman letters)",
            shortLabel = "Tenglish",
            promptHint = "Tenglish in Roman script, nenu ippudu vastunnanu.",
            whisperCode = "te",
            isRomanized = true,
            pairCode = "te",
            romanExample = "nenu ippudu vastunnanu",
        ),
        LanguageOption(
            code = "te",
            label = "Telugu (Telugu script)",
            shortLabel = "Telugu",
            promptHint = "తెలుగు లిపిలో, నేను ఇప్పుడు వస్తున్నాను.",
            pairCode = "tenglish",
            nativeScriptName = "Telugu",
        ),
        LanguageOption(
            code = "manglish",
            label = "Manglish (Malayalam in Roman letters)",
            shortLabel = "Manglish",
            promptHint = "Manglish in Roman script, njan ippo varam.",
            whisperCode = "ml",
            isRomanized = true,
            pairCode = "ml",
            romanExample = "njan ippo varam",
        ),
        LanguageOption(
            code = "ml",
            label = "Malayalam (Malayalam script)",
            shortLabel = "Malayalam",
            promptHint = "മലയാളം ലിപിയിൽ, ഞാൻ ഇപ്പോൾ വരുന്നു.",
            pairCode = "manglish",
            nativeScriptName = "Malayalam",
        ),
        LanguageOption(
            code = "mr_roman",
            label = "Marathi (Roman letters)",
            shortLabel = "Marathi (En)",
            promptHint = "Marathi in Roman script, mi atta yet ahe.",
            whisperCode = "mr",
            isRomanized = true,
            pairCode = "mr",
            romanExample = "mi atta yet ahe",
        ),
        LanguageOption(
            code = "mr",
            label = "Marathi (Devanagari script)",
            shortLabel = "Marathi",
            promptHint = "मराठी देवनागरीत, मी आत्ता येत आहे.",
            pairCode = "mr_roman",
            nativeScriptName = "Devanagari",
        ),
        LanguageOption(
            code = "ja_roman",
            label = "Japanese (Romaji)",
            shortLabel = "Romaji",
            promptHint = "Japanese in Romaji, ima ikimasu.",
            whisperCode = "ja",
            isRomanized = true,
            pairCode = "ja",
            romanExample = "ima ikimasu",
        ),
        LanguageOption(
            code = "ja",
            label = "Japanese (日本語)",
            shortLabel = "JA",
            promptHint = "自然な日本語です。",
            pairCode = "ja_roman",
            nativeScriptName = "Japanese",
        ),
        LanguageOption(
            code = "ko_roman",
            label = "Korean (Romanized)",
            shortLabel = "Korean (En)",
            promptHint = "Korean in Roman letters, annyeonghaseyo.",
            whisperCode = "ko",
            isRomanized = true,
            pairCode = "ko",
            romanExample = "annyeonghaseyo",
        ),
        LanguageOption(
            code = "ko",
            label = "Korean (한국어)",
            shortLabel = "KO",
            promptHint = "자연스러운 한국어입니다.",
            pairCode = "ko_roman",
            nativeScriptName = "Hangul",
        ),
        LanguageOption(
            code = "zh_roman",
            label = "Chinese (Pinyin)",
            shortLabel = "Pinyin",
            promptHint = "Chinese in Pinyin, wo xianzai guolai.",
            whisperCode = "zh",
            isRomanized = true,
            pairCode = "zh",
            romanExample = "wo xianzai guolai",
        ),
        LanguageOption(
            code = "zh",
            label = "Chinese (中文)",
            shortLabel = "ZH",
            promptHint = "自然流畅的中文。",
            pairCode = "zh_roman",
            nativeScriptName = "Chinese",
        ),
        LanguageOption(
            code = "ar_roman",
            label = "Arabic (Romanized)",
            shortLabel = "Arabic (En)",
            promptHint = "Arabic in Roman letters, marhaba keef halak.",
            whisperCode = "ar",
            isRomanized = true,
            pairCode = "ar",
            romanExample = "marhaba keef halak",
        ),
        LanguageOption(
            code = "ar",
            label = "Arabic (العربية)",
            shortLabel = "AR",
            promptHint = "العربية الفصحى.",
            pairCode = "ar_roman",
            nativeScriptName = "Arabic",
        ),
        LanguageOption("es", "Spanish", "ES", "Español natural."),
        LanguageOption("fr", "French", "FR", "Français naturel."),
        LanguageOption("de", "German", "DE", "Natürliches Deutsch."),
    )

    val languageFamilies: List<LanguageFamily> = listOf(
        LanguageFamily("auto", "Auto Detect", "100+ languages automatically", "auto"),
        LanguageFamily("en", "English", "Standard English", "en"),
        LanguageFamily("hi", "Hindi", "Hinglish or Devanagari", "hi", "हिंदी", "hinglish", "Hinglish"),
        LanguageFamily("kn", "Kannada", "Kanglish or Kannada script", "kn", "ಕನ್ನಡ", "kanglish", "Kanglish"),
        LanguageFamily("ta", "Tamil", "Tanglish or Tamil script", "ta", "தமிழ்", "tanglish", "Tanglish"),
        LanguageFamily("te", "Telugu", "Tenglish or Telugu script", "te", "తెలుగు", "tenglish", "Tenglish"),
        LanguageFamily("ml", "Malayalam", "Manglish or Malayalam script", "ml", "മലയാളം", "manglish", "Manglish"),
        LanguageFamily("mr", "Marathi", "English letters or Devanagari", "mr", "मराठी", "mr_roman", "Romanized"),
        LanguageFamily("ja", "Japanese", "Romaji or Japanese script", "ja", "日本語", "ja_roman", "Romaji"),
        LanguageFamily("ko", "Korean", "Romanized or Hangul", "ko", "한국어", "ko_roman", "Romanized"),
        LanguageFamily("zh", "Chinese", "Pinyin or Chinese script", "zh", "中文", "zh_roman", "Pinyin"),
        LanguageFamily("ar", "Arabic", "Romanized or Arabic script", "ar", "العربية", "ar_roman", "Romanized"),
        LanguageFamily("es", "Spanish", "Español", "es"),
        LanguageFamily("fr", "French", "Français", "fr"),
        LanguageFamily("de", "German", "Deutsch", "de"),
    )

    private val languageByCode: Map<String, LanguageOption> = languages.associateBy { it.code }
    private val languageOrder: Map<String, Int> = languages.mapIndexed { idx, opt -> opt.code to idx }.toMap()

    fun languageShortLabel(code: String): String =
        languageByCode[code]?.shortLabel ?: code.uppercase()

    fun languageFullLabel(code: String): String =
        languageByCode[code]?.label ?: code

    fun isRomanizedCode(code: String): Boolean =
        languageByCode[code]?.isRomanized == true

    fun hasRomanizedLanguage(codes: Set<String>): Boolean =
        codes.any { isRomanizedCode(it) }

    fun whisperLanguageCode(code: String?): String? {
        if (code.isNullOrBlank() || code == "auto") return null
        return languageByCode[code]?.whisperCode ?: code
    }

    /** Toggles a language code while enforcing mutual exclusion with its paired script. */
    fun toggleLanguageSelection(current: Set<String>, code: String): ImmutableSet<String> {
        val mutable = current.toMutableSet()
        if (code in mutable) {
            if (mutable.size > 1) mutable.remove(code)
            return mutable.toImmutableSet()
        }
        languageByCode[code]?.pairCode?.let(mutable::remove)
        mutable.add(code)
        return mutable.ifEmpty { persistentSetOf("auto") }.toImmutableSet()
    }

    /** Toggles a language family card, defaulting non-Latin languages to Roman/English letters. */
    fun toggleLanguageFamily(current: Set<String>, family: LanguageFamily): ImmutableSet<String> {
        val selectedInFamily = family.activeCode(current)
        if (selectedInFamily != null) {
            val remaining = current - selectedInFamily
            return remaining.ifEmpty { current }.toImmutableSet()
        }
        val defaultCode = family.romanCode ?: family.nativeCode
        return toggleLanguageSelection(current, defaultCode)
    }

    /** Switches an active non-Latin family between its Roman/English and native script codes. */
    fun selectFamilyScript(
        current: Set<String>,
        family: LanguageFamily,
        useRoman: Boolean,
    ): ImmutableSet<String> {
        val target = if (useRoman) (family.romanCode ?: family.nativeCode) else family.nativeCode
        val mutable = current.toMutableSet()
        mutable.remove(family.nativeCode)
        family.romanCode?.let(mutable::remove)
        mutable.add(target)
        return mutable.toImmutableSet()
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

    private fun orderedSelection(codes: Set<String>): List<String> =
        codes.sortedBy { languageOrder[it] ?: Int.MAX_VALUE }

    /** Builds a compact Whisper prompt combining selected language cues and custom dictionary terms. */
    fun buildWhisperPrompt(selectedLanguages: Set<String>, dictionaryTerms: List<String>): String? {
        val ordered = orderedSelection(selectedLanguages)
        val parts = buildList {
            ordered.mapNotNull { languageByCode[it]?.promptHint }
                .filter { it.isNotBlank() }
                .forEach { add(it) }
            if (dictionaryTerms.isNotEmpty()) add(dictionaryTerms.take(40).joinToString(", "))
        }
        return parts.takeIf { it.isNotEmpty() }?.joinToString(" ")
    }

    /** Builds Stage 3 LLM instructions enforcing the user's selected languages and scripts. */
    fun buildLlmLanguageRules(selectedLanguages: Set<String>): String {
        val specific = orderedSelection(selectedLanguages).filterNot { it == "auto" }
        val rules = mutableListOf<String>()
        if (specific.isNotEmpty()) {
            val labels = specific.joinToString(", ") { languageFullLabel(it) }
            rules.add("Preferred output languages and scripts: $labels. Keep words in their matching selected script and avoid switching to unrelated languages.")
        }
        for (code in specific) {
            val option = languageByCode[code] ?: continue
            if (option.isRomanized) {
                val baseName = option.whisperCode?.let(::languageFullLabel) ?: option.label
                val example = option.romanExample?.let { " (e.g., '$it')" }.orEmpty()
                rules.add("Whenever $baseName words appear, transliterate them into natural ${option.shortLabel} using Roman/English letters$example. Never output native non-Latin characters.")
            } else if (!option.nativeScriptName.isNullOrBlank()) {
                rules.add("Write ${option.shortLabel} words strictly in standard ${option.nativeScriptName} script.")
            }
        }
        return rules.joinToString(" ")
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
data class ModelOption(val id: String, val label: String, val hint: String)

/** Selectable transcription language and script option. */
data class LanguageOption(
    val code: String,
    val label: String,
    val shortLabel: String,
    val promptHint: String = "",
    val whisperCode: String? = null,
    val isRomanized: Boolean = false,
    val pairCode: String? = null,
    val nativeScriptName: String? = null,
    val romanExample: String? = null,
)

/** Grouped language card supporting optional Roman vs native script sub-selection. */
data class LanguageFamily(
    val id: String,
    val title: String,
    val subtitle: String,
    val nativeCode: String,
    val nativeScriptLabel: String? = null,
    val romanCode: String? = null,
    val romanLabel: String? = null,
) {
    val hasScriptChoice: Boolean get() = romanCode != null
    fun activeCode(selected: Set<String>): String? = when {
        romanCode != null && romanCode in selected -> romanCode
        nativeCode in selected -> nativeCode
        else -> null
    }
    fun isSelected(selected: Set<String>): Boolean = activeCode(selected) != null
    fun isRomanSelected(selected: Set<String>): Boolean = romanCode != null && romanCode in selected
}
