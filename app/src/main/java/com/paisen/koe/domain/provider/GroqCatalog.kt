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
        LanguageOption("en", "English", "EN", "Clear English prose."),
        LanguageOption(
            "hinglish",
            "Hinglish (Hindi in Roman letters)",
            "Hinglish",
            "Hinglish in Roman script, yaar, main abhi aa raha hoon.",
        ),
        LanguageOption(
            "kanglish",
            "Kanglish (Kannada in Roman letters)",
            "Kanglish",
            "Kanglish in Roman script, naanu eega office ge hogtiddini.",
        ),
        LanguageOption(
            "hi",
            "Hindi (Devanagari script)",
            "Hindi",
            "हिंदी देवनागरी लिपि में, मैं अभी आ रहा हूँ।",
        ),
        LanguageOption(
            "kn",
            "Kannada (Kannada script)",
            "Kannada",
            "ಕನ್ನಡ ಲಿಪಿಯಲ್ಲಿ, ನಾನು ಈಗ ಕಚೇರಿಗೆ ಹೋಗುತ್ತಿದ್ದೇನೆ.",
        ),
        LanguageOption("ta", "Tamil", "Tamil", "தமிழ் எழுத்தில், நான் இப்போது வருகிறேன்."),
        LanguageOption("te", "Telugu", "Telugu", "తెలుగు లిపిలో, నేను ఇప్పుడు వస్తున్నాను."),
        LanguageOption("ml", "Malayalam", "Malayalam", "മലയാളം ലിപിയിൽ, ഞാൻ ഇപ്പോൾ വരുന്നു."),
        LanguageOption("mr", "Marathi", "Marathi", "मराठी देवनागरीत, मी आत्ता येत आहे."),
        LanguageOption("es", "Spanish", "ES", "Español natural."),
        LanguageOption("fr", "French", "FR", "Français naturel."),
        LanguageOption("de", "German", "DE", "Natürliches Deutsch."),
        LanguageOption("ja", "Japanese", "JA", "自然な日本語です。"),
        LanguageOption("ko", "Korean", "KO", "자연스러운 한국어입니다."),
        LanguageOption("zh", "Chinese", "ZH", "自然流畅的中文。"),
        LanguageOption("ar", "Arabic", "AR", "العربية الفصحى."),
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

    /** Builds a compact Whisper prompt combining selected language cues and custom dictionary terms. */
    fun buildWhisperPrompt(selectedLanguages: Set<String>, dictionaryTerms: List<String>): String? {
        val ordered = orderedSelection(selectedLanguages)
        val promptByCode = languages.associateBy({ it.code }, { it.promptHint })
        val parts = buildList {
            ordered.mapNotNull { promptByCode[it] }
                .filter { it.isNotBlank() }
                .forEach { add(it) }
            if (dictionaryTerms.isNotEmpty()) {
                add(dictionaryTerms.take(40).joinToString(", "))
            }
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
        if ("hinglish" in selectedLanguages) {
            rules.add("Whenever Hindi words or Devanagari script appear, transliterate them into natural Hinglish using Roman/English letters (e.g., 'main abhi aa raha hoon'). Never output Devanagari characters.")
        } else if ("hi" in selectedLanguages) {
            rules.add("Write Hindi words strictly in standard Devanagari script (not Arabic/Urdu or Roman script unless English).")
        }
        if ("kanglish" in selectedLanguages) {
            rules.add("Whenever Kannada words or Kannada Unicode script appear, transliterate them into natural Kanglish using Roman/English letters (e.g., 'naanu eega office ge barthini'). Never output Kannada Unicode characters.")
        } else if ("kn" in selectedLanguages) {
            rules.add("Write Kannada words strictly in standard Kannada script.")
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
    val promptHint: String = "",
)
