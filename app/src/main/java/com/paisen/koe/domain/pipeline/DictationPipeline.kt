package com.paisen.koe.domain.pipeline

import com.paisen.koe.domain.model.AppStyleMapping
import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.model.ProcessingStage
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.domain.provider.CleanupProvider
import com.paisen.koe.domain.provider.CleanupRequest
import com.paisen.koe.domain.provider.SttProvider

/** Input parameters for executing a full dictation pass. */
data class DictationContext(
    val audioBytes: ByteArray,
    val fileName: String,
    val mimeType: String,
    val sttModel: String,
    val cleanupModel: String,
    val selectedLanguages: Set<String> = setOf("auto"),
    val activeStyleId: String,
    val appPackage: String? = null,
    val appLabel: String? = null,
    val selectedText: String? = null,
    val dictionary: List<DictEntry> = emptyList(),
    val snippets: List<Snippet> = emptyList(),
    val styles: List<StylePreset> = emptyList(),
    val appMappings: List<AppStyleMapping> = emptyList(),
)

/** Result produced by the 3-stage Groq dictation pipeline. */
data class DictationOutput(
    val entry: DictationEntry,
    val usedLlm: Boolean,
)

/** Coordinates Stage 1 STT, Stage 2 deterministic pre-pass, and Stage 3 LLM cleanup. */
class DictationPipeline(
    private val sttProvider: SttProvider,
    private val cleanupProvider: CleanupProvider,
    private val clockMs: () -> Long = { System.currentTimeMillis() },
) {
    /** Executes transcription, deterministic cleanup, and optional LLM rewriting. */
    suspend fun execute(
        context: DictationContext,
        onStageChanged: (ProcessingStage) -> Unit = {},
    ): Result<DictationOutput> {
        val style = resolveStyle(context)
        val dictionaryTerms = context.dictionary
            .map { it.replacement.trim() }
            .filter { it.isNotEmpty() }
            .distinct()

        onStageChanged(ProcessingStage.TRANSCRIBING)
        val sttResult = sttProvider.transcribe(
            audioBytes = context.audioBytes,
            fileName = context.fileName,
            mimeType = context.mimeType,
            model = context.sttModel,
            selectedLanguages = context.selectedLanguages,
            dictionaryTerms = dictionaryTerms,
        ).getOrElse { return Result.failure(it) }

        val langs = context.selectedLanguages.ifEmpty { setOf("auto") }
        val prePass = DeterministicCleaner.process(
            rawText = sttResult.rawText,
            dictionary = context.dictionary,
            snippets = context.snippets,
            style = style,
            selectedText = context.selectedText,
            selectedLanguages = langs,
        )

        var llmMs = 0L
        var usedLlm = false
        val postLlmText = if (prePass.shouldRunLlm && prePass.text.isNotBlank()) {
            onStageChanged(ProcessingStage.CLEANING)
            val llmResult = cleanupProvider.cleanup(
                CleanupRequest(
                    text = prePass.text,
                    style = style,
                    model = context.cleanupModel,
                    selectedLanguages = langs,
                    selectedText = context.selectedText,
                    preserveTokens = prePass.preservedTokens,
                ),
            ).getOrElse { return Result.failure(it) }
            llmMs = llmResult.latencyMs
            usedLlm = true
            llmResult.cleanedText
        } else {
            prePass.text
        }

        val finalText = DeterministicCleaner.finalizeMarkers(postLlmText)
        val prePassDisplay = DeterministicCleaner.finalizeMarkers(prePass.text)
        val entry = DictationEntry(
            rawText = sttResult.rawText.trim(),
            cleanedText = prePassDisplay,
            finalText = finalText,
            appPackage = context.appPackage,
            appLabel = context.appLabel,
            styleId = style.id,
            styleName = style.name,
            sttMs = sttResult.latencyMs,
            llmMs = llmMs,
            wordCount = DeterministicCleaner.countWords(finalText),
            isCommandMode = !context.selectedText.isNullOrBlank(),
            createdAtEpochMs = clockMs(),
        )
        return Result.success(DictationOutput(entry = entry, usedLlm = usedLlm))
    }

    /** Re-applies an updated style to an existing dictation entry using its raw text. */
    suspend fun restyle(
        entry: DictationEntry,
        targetStyle: StylePreset,
        cleanupModel: String,
        dictionary: List<DictEntry>,
        snippets: List<Snippet>,
        selectedLanguages: Set<String> = setOf("auto"),
    ): Result<DictationEntry> {
        val prePass = DeterministicCleaner.process(
            rawText = entry.rawText,
            dictionary = dictionary,
            snippets = snippets,
            style = targetStyle,
            selectedText = null,
            selectedLanguages = selectedLanguages,
        )

        var llmMs = 0L
        val postLlmText = if (prePass.shouldRunLlm && prePass.text.isNotBlank()) {
            val llmResult = cleanupProvider.cleanup(
                CleanupRequest(
                    text = prePass.text,
                    style = targetStyle,
                    model = cleanupModel,
                    selectedLanguages = selectedLanguages,
                    preserveTokens = prePass.preservedTokens,
                ),
            ).getOrElse { return Result.failure(it) }
            llmMs = llmResult.latencyMs
            llmResult.cleanedText
        } else {
            prePass.text
        }

        val finalText = DeterministicCleaner.finalizeMarkers(postLlmText)
        return Result.success(
            entry.copy(
                cleanedText = DeterministicCleaner.finalizeMarkers(prePass.text),
                finalText = finalText,
                styleId = targetStyle.id,
                styleName = targetStyle.name,
                llmMs = llmMs,
                wordCount = DeterministicCleaner.countWords(finalText),
            ),
        )
    }

    private fun resolveStyle(context: DictationContext): StylePreset {
        val mappedStyleId = context.appPackage?.let { pkg ->
            context.appMappings.firstOrNull { it.packageName == pkg }?.styleId
        }
        val targetId = mappedStyleId ?: context.activeStyleId
        return context.styles.firstOrNull { it.id == targetId }
            ?: context.styles.firstOrNull { it.id == context.activeStyleId }
            ?: context.styles.first()
    }
}
