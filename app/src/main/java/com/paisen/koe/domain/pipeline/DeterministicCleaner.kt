package com.paisen.koe.domain.pipeline

import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.model.StylePreset
import com.paisen.koe.domain.provider.GroqCatalog

/** Result of Stage 2 deterministic preprocessing prior to optional LLM cleanup. */
data class DeterministicPassResult(
    val text: String,
    val shouldRunLlm: Boolean,
    val preservedTokens: List<String>,
)

/** Zero-latency deterministic text cleanup, dictionary/snippet expansion, and fast-path routing. */
object DeterministicCleaner {
    private val fillerRegex = Regex(
        """(?i)(?:^|(?<=\s))(um+|uh+|erm+|uhm+|hmm+)(?:[,\s]+|(?=[.!?\n]|$))""",
    )
    private val newParagraphRegex = Regex("""(?i)[,\s]*\bnew\s+paragraph\b[.,!?\s]*""")
    private val newLineRegex = Regex("""(?i)[,\s]*\bnew\s+line\b[.,!?\s]*""")
    private val selfCorrectionRegex = Regex(
        """(?i)\b(actually|i\s+mean|no\s+wait|scratch\s+that|rather|wait\s+no)\b""",
    )
    private val listCueRegex = Regex(
        """(?i)(?:\bfirst\b.*\bsecond\b|\bone\b.*\btwo\b|\bnumber\s+one\b|\bfirstly\b)""",
    )
    private val multiSpaceRegex = Regex("""[ \t]{2,}""")
    private val spaceBeforePunctRegex = Regex("""\s+([,.;!?])""")

    /** Runs deterministic pre-pass and determines whether Stage 3 LLM cleanup is needed. */
    fun process(
        rawText: String,
        dictionary: List<DictEntry>,
        snippets: List<Snippet>,
        style: StylePreset,
        selectedText: String? = null,
        selectedLanguages: Set<String> = setOf("auto"),
    ): DeterministicPassResult {
        var working = rawText.trim()
        val preserved = mutableListOf<String>()

        working = stripFillers(working)
        working = applyVoiceLineCommands(working)
        working = applySnippets(working, snippets, preserved)
        working = applyDictionary(working, dictionary, preserved)
        working = normalizeSpacing(working)

        val shouldRunLlm = shouldInvokeLlm(
            text = working,
            style = style,
            selectedText = selectedText,
            selectedLanguages = selectedLanguages,
        )

        return DeterministicPassResult(
            text = working,
            shouldRunLlm = shouldRunLlm,
            preservedTokens = preserved.distinct(),
        )
    }

    /** Converts [[NL]] and [[NP]] tokens into real newlines for final cursor insertion. */
    fun finalizeMarkers(text: String): String {
        val withParagraphs = text
            .replace(Regex("""\s*\[\[NP\]\]\s*"""), "\n\n")
            .replace(Regex("""\s*\[\[NL\]\]\s*"""), "\n")
        return withParagraphs
            .lines()
            .joinToString("\n") { line ->
                line.replace(multiSpaceRegex, " ").trim()
            }
            .trim()
    }

    /** Counts words in finalized dictation output. */
    fun countWords(text: String): Int {
        val trimmed = text.trim()
        if (trimmed.isEmpty()) return 0
        return trimmed.split(Regex("""\s+""")).size
    }

    private fun stripFillers(input: String): String {
        return fillerRegex.replace(input, " ").trim()
    }

    private fun applyVoiceLineCommands(input: String): String {
        var result = newParagraphRegex.replace(input) { " [[NP]] " }
        result = newLineRegex.replace(result) { " [[NL]] " }
        return result
    }

    private fun applySnippets(
        input: String,
        snippets: List<Snippet>,
        preserved: MutableList<String>,
    ): String {
        var result = input
        val ordered = snippets
            .filter { it.trigger.isNotBlank() }
            .sortedByDescending { it.trigger.length }
        for (snippet in ordered) {
            val pattern = Regex("""(?i)\b${Regex.escape(snippet.trigger.trim())}\b""")
            if (pattern.containsMatchIn(result)) {
                result = pattern.replace(result) { snippet.expansion }
                preserved.add(snippet.expansion)
            }
        }
        return result
    }

    private fun applyDictionary(
        input: String,
        dictionary: List<DictEntry>,
        preserved: MutableList<String>,
    ): String {
        var result = input
        val ordered = dictionary
            .filter { it.spoken.isNotBlank() }
            .sortedByDescending { it.spoken.length }
        for (entry in ordered) {
            val pattern = Regex("""(?i)\b${Regex.escape(entry.spoken.trim())}\b""")
            if (pattern.containsMatchIn(result)) {
                result = pattern.replace(result) { entry.replacement }
                preserved.add(entry.replacement)
            }
        }
        return result
    }

    private fun normalizeSpacing(input: String): String {
        return input
            .replace(spaceBeforePunctRegex, "$1")
            .replace(multiSpaceRegex, " ")
            .trim()
    }

    private fun shouldInvokeLlm(
        text: String,
        style: StylePreset,
        selectedText: String?,
        selectedLanguages: Set<String>,
    ): Boolean {
        if (!selectedText.isNullOrBlank()) return true
        if (GroqCatalog.hasRomanizedLanguage(selectedLanguages)) return true
        if (style.id == "raw") return false
        val specificLanguages = selectedLanguages.filterNot { it == "auto" }
        if (specificLanguages.size > 1 || ("auto" in selectedLanguages && specificLanguages.isNotEmpty())) {
            return true
        }
        if (style.id != "clean") return true
        if (selfCorrectionRegex.containsMatchIn(text)) return true
        if (listCueRegex.containsMatchIn(text)) return true
        return false
    }
}
