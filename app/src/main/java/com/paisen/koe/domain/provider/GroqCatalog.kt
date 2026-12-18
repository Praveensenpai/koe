package com.paisen.koe.domain.provider

import com.paisen.koe.domain.model.AppStyleMapping
import com.paisen.koe.domain.model.StylePreset

/** Available Groq models, language choices, and built-in style presets. */
object GroqCatalog {
    const val BASE_URL = "https://api.groq.com/openai/v1"
    const val DEFAULT_STT_MODEL = "whisper-large-v3-turbo"
    const val DEFAULT_CLEANUP_MODEL = "openai/gpt-oss-20b"

    val sttModels: List<ModelOption> = listOf(
        ModelOption(
            id = "whisper-large-v3-turbo",
            label = "Whisper Large v3 Turbo",
            hint = "Fastest multilingual STT",
        ),
        ModelOption(
            id = "whisper-large-v3",
            label = "Whisper Large v3",
            hint = "Maximum accuracy",
        ),
    )

    val cleanupModels: List<ModelOption> = listOf(
        ModelOption(
            id = "openai/gpt-oss-20b",
            label = "GPT-OSS 20B",
            hint = "Fast low-latency cleanup",
        ),
        ModelOption(
            id = "openai/gpt-oss-120b",
            label = "GPT-OSS 120B",
            hint = "Heavy reasoning and rewrites",
        ),
        ModelOption(
            id = "llama-3.1-8b-instant",
            label = "Llama 3.1 8B Instant",
            hint = "Ultra-fast fallback",
        ),
        ModelOption(
            id = "llama-3.3-70b-versatile",
            label = "Llama 3.3 70B Versatile",
            hint = "High-precision formatting",
        ),
    )

    val languages: List<LanguageOption> = listOf(
        LanguageOption("auto", "Auto (100+ languages)"),
        LanguageOption("en", "English"),
        LanguageOption("ja", "Japanese"),
        LanguageOption("hi", "Hindi"),
        LanguageOption("es", "Spanish"),
        LanguageOption("fr", "French"),
        LanguageOption("de", "German"),
        LanguageOption("pt", "Portuguese"),
        LanguageOption("ko", "Korean"),
        LanguageOption("zh", "Chinese"),
        LanguageOption("ar", "Arabic"),
    )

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

/** Selectable transcription language option. */
data class LanguageOption(
    val code: String,
    val label: String,
)
