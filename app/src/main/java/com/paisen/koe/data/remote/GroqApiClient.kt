package com.paisen.koe.data.remote

import com.paisen.koe.domain.provider.CleanupProvider
import com.paisen.koe.domain.provider.CleanupRequest
import com.paisen.koe.domain.provider.CleanupResult
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.KoeFailure
import com.paisen.koe.domain.provider.SttProvider
import com.paisen.koe.domain.provider.SttResult
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.IOException
import java.util.concurrent.TimeUnit

/** OkHttp-backed Groq client handling key verification, Whisper STT, and LLM cleanup. */
class GroqApiClient(
    private val keyProvider: () -> String?,
    private val baseUrl: String = GroqCatalog.BASE_URL,
    private val client: OkHttpClient = defaultOkHttpClient(),
) : SttProvider, CleanupProvider {

    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
    }

    override suspend fun verifyApiKey(apiKey: String): Result<Unit> = withContext(Dispatchers.IO) {
        val trimmed = apiKey.trim()
        if (trimmed.isEmpty()) return@withContext Result.failure(KoeFailure.InvalidApiKey)

        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/models")
            .get()
            .header("Authorization", "Bearer $trimmed")
            .build()

        executeCall(request) { Unit }
    }

    override suspend fun transcribe(
        audioBytes: ByteArray,
        fileName: String,
        mimeType: String,
        model: String,
        selectedLanguages: Set<String>,
        dictionaryTerms: List<String>,
    ): Result<SttResult> = withContext(Dispatchers.IO) {
        val apiKey = keyProvider()?.trim().orEmpty()
        if (apiKey.isEmpty()) return@withContext Result.failure(KoeFailure.MissingApiKey)

        val bodyBuilder = MultipartBody.Builder()
            .setType(MultipartBody.FORM)
            .addFormDataPart(
                "file",
                fileName,
                audioBytes.toRequestBody(mimeType.toMediaType()),
            )
            .addFormDataPart("model", model)
            .addFormDataPart("response_format", "text")

        val singleCode = selectedLanguages.singleOrNull()
        val whisperLang = when (singleCode) {
            null, "", "auto" -> null
            "hinglish" -> "hi"
            "kanglish" -> "kn"
            else -> singleCode
        }
        if (whisperLang != null) {
            bodyBuilder.addFormDataPart("language", whisperLang)
        }
        val promptParts = buildList {
            if ("hinglish" in selectedLanguages) add("Hinglish in Roman script, yaar, main aa raha hoon.")
            if ("kanglish" in selectedLanguages) add("Kanglish in Roman script, naanu office ge hogtiddini.")
            if (dictionaryTerms.isNotEmpty()) add(dictionaryTerms.take(40).joinToString(", "))
        }
        if (promptParts.isNotEmpty()) {
            bodyBuilder.addFormDataPart("prompt", promptParts.joinToString(" "))
        }

        val request = Request.Builder()
            .url("${baseUrl.trimEnd('/')}/audio/transcriptions")
            .post(bodyBuilder.build())
            .header("Authorization", "Bearer $apiKey")
            .build()

        val startMs = System.currentTimeMillis()
        executeCall(request) { bodyText ->
            SttResult(
                rawText = bodyText.trim(),
                latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
            )
        }
    }

    override suspend fun cleanup(request: CleanupRequest): Result<CleanupResult> =
        withContext(Dispatchers.IO) {
            val apiKey = keyProvider()?.trim().orEmpty()
            if (apiKey.isEmpty()) return@withContext Result.failure(KoeFailure.MissingApiKey)

            val payload = ChatCompletionRequestDto(
                model = request.model,
                messages = listOf(
                    ChatMessageDto("system", buildSystemPrompt(request)),
                    ChatMessageDto("user", buildUserPrompt(request)),
                ),
            )
            val bodyString = json.encodeToString(ChatCompletionRequestDto.serializer(), payload)
            val httpRequest = Request.Builder()
                .url("${baseUrl.trimEnd('/')}/chat/completions")
                .post(bodyString.toRequestBody("application/json".toMediaType()))
                .header("Authorization", "Bearer $apiKey")
                .build()

            val startMs = System.currentTimeMillis()
            executeCall(httpRequest) { rawJson ->
                val parsed = json.decodeFromString(ChatCompletionResponseDto.serializer(), rawJson)
                val output = parsed.choices.firstOrNull()?.message?.content?.trim()
                if (output.isNullOrEmpty()) {
                    request.text
                } else {
                    output
                }
            }.map { text ->
                CleanupResult(
                    cleanedText = text,
                    latencyMs = (System.currentTimeMillis() - startMs).coerceAtLeast(1L),
                )
            }
        }

    private inline fun <T> executeCall(
        request: Request,
        transform: (String) -> T,
    ): Result<T> {
        return try {
            client.newCall(request).execute().use { response ->
                val bodyString = response.body?.string().orEmpty()
                if (response.isSuccessful) {
                    Result.success(transform(bodyString))
                } else {
                    Result.failure(mapHttpError(response.code, bodyString))
                }
            }
        } catch (_: IOException) {
            Result.failure(KoeFailure.NetworkUnavailable)
        } catch (ex: Exception) {
            Result.failure(KoeFailure.Unexpected(ex.message ?: "Request failed"))
        }
    }

    private fun mapHttpError(code: Int, body: String): KoeFailure {
        return when (code) {
            401, 403 -> KoeFailure.InvalidApiKey
            429 -> KoeFailure.RateLimited
            else -> {
                val parsedDetail = runCatching {
                    json.decodeFromString(GroqErrorEnvelopeDto.serializer(), body)
                        .error?.message
                }.getOrNull()
                KoeFailure.ServerError(code, parsedDetail ?: "Request failed")
            }
        }
    }

    private fun buildSystemPrompt(request: CleanupRequest): String {
        val preserveLine = if (request.preserveTokens.isNotEmpty()) {
            "Preserve these exact literal strings unchanged: ${request.preserveTokens.joinToString(" | ")}."
        } else {
            ""
        }
        val langs = request.selectedLanguages
        val scriptRules = buildList {
            if ("hinglish" in langs) {
                add("Whenever Hindi words or Devanagari script appear, transliterate them into natural Hinglish using Roman/English letters (e.g., 'main abhi aa raha hoon'). Never output Devanagari characters.")
            } else if ("hi" in langs) {
                add("Output Hindi in standard Devanagari script.")
            }
            if ("kanglish" in langs) {
                add("Whenever Kannada words or Kannada Unicode script appear, transliterate them into natural Kanglish using Roman/English letters (e.g., 'naanu eega office ge barthini'). Never output Kannada Unicode characters.")
            } else if ("kn" in langs) {
                add("Output Kannada in standard Kannada script.")
            }
        }.joinToString(" ")
        return if (!request.selectedText.isNullOrBlank()) {
            """
            You rewrite selected text according to a spoken voice instruction.
            Return ONLY the replacement text with no explanations, quotes, or markdown wrappers.
            Style instructions: ${request.style.instructions}
            Preserve [[NL]] and [[NP]] tokens verbatim if present.
            $scriptRules
            $preserveLine
            """.trimIndent()
        } else {
            """
            You polish voice dictation transcripts for immediate cursor insertion.
            Rules:
            1. Resolve self-corrections and backtracking (e.g., "at 5, actually 6" -> "at 6").
            2. Format spoken lists cleanly when enumerated.
            3. Apply the requested style: ${request.style.instructions}
            4. Preserve [[NL]] and [[NP]] markers verbatim.
            5. Return ONLY the final text with no commentary or surrounding quotes.
            $scriptRules
            $preserveLine
            """.trimIndent()
        }
    }

    private fun buildUserPrompt(request: CleanupRequest): String {
        return if (!request.selectedText.isNullOrBlank()) {
            "Selected text:\n${request.selectedText}\n\nSpoken instruction:\n${request.text}"
        } else {
            request.text
        }
    }

    companion object {
        fun defaultOkHttpClient(): OkHttpClient = OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .readTimeout(45, TimeUnit.SECONDS)
            .writeTimeout(45, TimeUnit.SECONDS)
            .build()
    }
}
