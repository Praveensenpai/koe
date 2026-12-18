package com.paisen.koe

import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.pipeline.DeterministicCleaner
import com.paisen.koe.domain.provider.GroqCatalog
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DeterministicCleanerTest {
    private val cleanStyle = GroqCatalog.builtInStyles.first { it.id == "clean" }
    private val rawStyle = GroqCatalog.builtInStyles.first { it.id == "raw" }
    private val emailStyle = GroqCatalog.builtInStyles.first { it.id == "email" }

    @Test
    fun stripsFillersAndExpandsDictionaryAndSnippets() {
        val result = DeterministicCleaner.process(
            rawText = "Um please send my email to uh koy today erm",
            dictionary = listOf(DictEntry(1, "koy", "Koe", 1L)),
            snippets = listOf(Snippet(1, "my email", "hi@paisen.dev", 1L)),
            style = cleanStyle,
        )
        assertEquals("please send hi@paisen.dev to Koe today", result.text)
        assertFalse(result.shouldRunLlm)
        assertTrue(result.preservedTokens.contains("hi@paisen.dev"))
        assertTrue(result.preservedTokens.contains("Koe"))
    }

    @Test
    fun convertsNewLineAndNewParagraphCommands() {
        val pre = DeterministicCleaner.process(
            rawText = "First line new line second line new paragraph third paragraph",
            dictionary = emptyList(),
            snippets = emptyList(),
            style = rawStyle,
        )
        val finalized = DeterministicCleaner.finalizeMarkers(pre.text)
        assertEquals("First line\nsecond line\n\nthird paragraph", finalized)
        assertFalse(pre.shouldRunLlm)
    }

    @Test
    fun fastPathTriggersLlmForBacktrackingListsStylesAndCommandMode() {
        val backtrack = DeterministicCleaner.process(
            rawText = "Meet at 5 actually 6",
            dictionary = emptyList(),
            snippets = emptyList(),
            style = cleanStyle,
        )
        assertTrue(backtrack.shouldRunLlm)

        val listCue = DeterministicCleaner.process(
            rawText = "First buy milk second write tests",
            dictionary = emptyList(),
            snippets = emptyList(),
            style = cleanStyle,
        )
        assertTrue(listCue.shouldRunLlm)

        val nonCleanStyle = DeterministicCleaner.process(
            rawText = "Hey team let's ship this",
            dictionary = emptyList(),
            snippets = emptyList(),
            style = emailStyle,
        )
        assertTrue(nonCleanStyle.shouldRunLlm)

        val commandMode = DeterministicCleaner.process(
            rawText = "Make this shorter",
            dictionary = emptyList(),
            snippets = emptyList(),
            style = cleanStyle,
            selectedText = "This sentence is way too verbose right now.",
        )
        assertTrue(commandMode.shouldRunLlm)
    }
}
