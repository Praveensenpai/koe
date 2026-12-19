package com.paisen.koe

import com.paisen.koe.domain.model.BubbleVisibilityMode
import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.Snippet
import com.paisen.koe.domain.model.UserSettings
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

        val kanglishMode = DeterministicCleaner.process(
            rawText = "ನಾನು ಈಗ ಬರ್ತೀನಿ",
            dictionary = emptyList(),
            snippets = emptyList(),
            style = cleanStyle,
            selectedLanguages = setOf("auto", "kanglish"),
        )
        assertTrue(kanglishMode.shouldRunLlm)

        val hinglishMode = DeterministicCleaner.process(
            rawText = "मैं अभी आ रहा हूँ",
            dictionary = emptyList(),
            snippets = emptyList(),
            style = cleanStyle,
            selectedLanguages = setOf("hinglish"),
        )
        assertTrue(hinglishMode.shouldRunLlm)

        val hindiKannadaMulti = DeterministicCleaner.process(
            rawText = "ನಾನು ಬರ್ತೀನಿ",
            dictionary = emptyList(),
            snippets = emptyList(),
            style = cleanStyle,
            selectedLanguages = setOf("hi", "kn"),
        )
        assertTrue(hindiKannadaMulti.shouldRunLlm)
    }

    @Test
    fun toggleLanguageSelectionAllowsMultiSelectAndResolvesScriptPairs() {
        val step1 = GroqCatalog.toggleLanguageSelection(setOf("auto"), "kanglish")
        assertEquals(setOf("auto", "kanglish"), step1)

        val step2 = GroqCatalog.toggleLanguageSelection(step1, "hinglish")
        assertEquals(setOf("auto", "kanglish", "hinglish"), step2)

        val step3 = GroqCatalog.toggleLanguageSelection(step2, "kn")
        assertEquals(setOf("auto", "hinglish", "kn"), step3)

        val singleGuard = GroqCatalog.toggleLanguageSelection(setOf("auto"), "auto")
        assertEquals(setOf("auto"), singleGuard)

        val tamilFamily = GroqCatalog.languageFamilies.first { it.id == "ta" }
        val withTamil = GroqCatalog.toggleLanguageFamily(setOf("en"), tamilFamily)
        assertEquals(setOf("en", "tanglish"), withTamil)

        val nativeTamil = GroqCatalog.selectFamilyScript(withTamil, tamilFamily, useRoman = false)
        assertEquals(setOf("en", "ta"), nativeTamil)

        val tanglishMode = DeterministicCleaner.process(
            rawText = "நான் இப்போ வரேன்",
            dictionary = emptyList(),
            snippets = emptyList(),
            style = cleanStyle,
            selectedLanguages = setOf("tanglish"),
        )
        assertTrue(tanglishMode.shouldRunLlm)
        assertEquals("ta", GroqCatalog.whisperLanguageCode("tanglish"))
        assertEquals("ja", GroqCatalog.whisperLanguageCode("ja_roman"))
    }

    @Test
    fun catalogOnlyContainsGptOss120bAndDefaultsToOnlyWhenTyping() {
        assertEquals(listOf("openai/gpt-oss-120b"), GroqCatalog.cleanupModels.map { it.id })
        assertFalse("openai/gpt-oss-20b" in GroqCatalog.validCleanupModelIds)
        assertEquals(BubbleVisibilityMode.ONLY_WHEN_TYPING, UserSettings().bubbleVisibilityMode)
    }
}
