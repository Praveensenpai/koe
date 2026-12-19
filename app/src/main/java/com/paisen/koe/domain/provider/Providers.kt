package com.paisen.koe.domain.provider

import com.paisen.koe.domain.model.StylePreset

/** Result of speech-to-text transcription. */
data class SttResult(
    val rawText: String,
    val latencyMs: Long,
)

/** Input payload for LLM cleanup or Command Mode rewriting. */
data class CleanupRequest(
    val text: String,
    val style: StylePreset,
    val model: String,
    val selectedLanguages: Set<String> = setOf("auto"),
    val selectedText: String? = null,
    val preserveTokens: List<String> = emptyList(),
)

/** Result of LLM post-processing. */
data class CleanupResult(
    val cleanedText: String,
    val latencyMs: Long,
)

/** Typed failure reasons surfaced across network, audio, and permissions. */
sealed class KoeFailure(val userMessage: String) : Exception(userMessage) {
    data object InvalidApiKey : KoeFailure("Invalid Groq key")
    data object NetworkUnavailable : KoeFailure("No internet connection")
    data object RateLimited : KoeFailure("Groq rate limit reached, retry shortly")
    data class ServerError(val code: Int, val detail: String) :
        KoeFailure("Groq error ($code): $detail")
    data object AudioTooShort : KoeFailure("Hold slightly longer to dictate")
    data object MissingApiKey : KoeFailure("Add your Groq API key in Settings")
    data class Unexpected(val detail: String) : KoeFailure(detail)
}

/** Speech-to-text provider abstraction. */
interface SttProvider {
    suspend fun transcribe(
        audioBytes: ByteArray,
        fileName: String,
        mimeType: String,
        model: String,
        selectedLanguages: Set<String>,
        dictionaryTerms: List<String>,
    ): Result<SttResult>
}

/** Text cleanup and Command Mode provider abstraction. */
interface CleanupProvider {
    suspend fun verifyApiKey(apiKey: String): Result<Unit>
    suspend fun cleanup(request: CleanupRequest): Result<CleanupResult>
}
