package com.paisen.koe

import com.paisen.koe.domain.model.AppStyleMapping
import com.paisen.koe.domain.model.DictEntry
import com.paisen.koe.domain.model.ProcessingStage
import com.paisen.koe.domain.pipeline.DictationContext
import com.paisen.koe.domain.pipeline.DictationPipeline
import com.paisen.koe.domain.provider.GroqCatalog
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class DictationPipelineTest {

    @Test
    fun skipsLlmOnCleanFastPathAndSeedsDictionaryTerms() = runTest {
        val stt = FakeSttProvider(nextText = "um hello koy")
        val llm = FakeCleanupProvider()
        val pipeline = DictationPipeline(stt, llm, clockMs = { 999L })

        val result = pipeline.execute(
            DictationContext(
                audioBytes = byteArrayOf(1, 2, 3),
                fileName = "dictation.wav",
                mimeType = "audio/wav",
                sttModel = GroqCatalog.DEFAULT_STT_MODEL,
                cleanupModel = GroqCatalog.DEFAULT_CLEANUP_MODEL,
                selectedLanguages = setOf("auto"),
                activeStyleId = "clean",
                dictionary = listOf(DictEntry(1, "koy", "Koe", 1L)),
                styles = GroqCatalog.builtInStyles,
            ),
        ).getOrThrow()

        assertEquals(listOf("Koe"), stt.lastDictionaryTerms)
        assertFalse(result.usedLlm)
        assertEquals(0, llm.cleanupCalls)
        assertEquals("hello Koe", result.entry.finalText)
        assertEquals(2, result.entry.wordCount)
    }

    @Test
    fun appliesAppAwareAutoStyleAndInvokesLlmStages() = runTest {
        val stt = FakeSttProvider(nextText = "hey can you send the report")
        val llm = FakeCleanupProvider { req -> "Email(${req.style.id}): ${req.text}" }
        val pipeline = DictationPipeline(stt, llm)
        val stages = mutableListOf<ProcessingStage>()

        val result = pipeline.execute(
            context = DictationContext(
                audioBytes = byteArrayOf(1, 2),
                fileName = "dictation.wav",
                mimeType = "audio/wav",
                sttModel = GroqCatalog.DEFAULT_STT_MODEL,
                cleanupModel = GroqCatalog.DEFAULT_CLEANUP_MODEL,
                selectedLanguages = setOf("en"),
                activeStyleId = "clean",
                appPackage = "com.google.android.gm",
                appLabel = "Gmail",
                styles = GroqCatalog.builtInStyles,
                appMappings = listOf(AppStyleMapping("com.google.android.gm", "Gmail", "email")),
            ),
            onStageChanged = { stages.add(it) },
        ).getOrThrow()

        assertTrue(result.usedLlm)
        assertEquals("email", result.entry.styleId)
        assertEquals("Email(email): hey can you send the report", result.entry.finalText)
        assertEquals(listOf(ProcessingStage.TRANSCRIBING, ProcessingStage.CLEANING), stages)
    }

    @Test
    fun invokesLlmWhenAutoAndKanglishMultiSelected() = runTest {
        val stt = FakeSttProvider(nextText = "ನಾನು ಬರ್ತೀನಿ")
        val llm = FakeCleanupProvider { "naanu barthini" }
        val pipeline = DictationPipeline(stt, llm)

        val result = pipeline.execute(
            DictationContext(
                audioBytes = byteArrayOf(1, 2),
                fileName = "dictation.wav",
                mimeType = "audio/wav",
                sttModel = GroqCatalog.DEFAULT_STT_MODEL,
                cleanupModel = GroqCatalog.DEFAULT_CLEANUP_MODEL,
                selectedLanguages = setOf("auto", "kanglish"),
                activeStyleId = "clean",
                styles = GroqCatalog.builtInStyles,
            ),
        ).getOrThrow()

        assertTrue(result.usedLlm)
        assertEquals(setOf("auto", "kanglish"), stt.lastSelectedLanguages)
        assertEquals("naanu barthini", result.entry.finalText)
    }
}
