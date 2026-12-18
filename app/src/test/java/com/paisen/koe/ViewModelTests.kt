package com.paisen.koe

import app.cash.turbine.test
import com.paisen.koe.domain.model.DictationEntry
import com.paisen.koe.domain.pipeline.DictationPipeline
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.KoeFailure
import com.paisen.koe.ui.feature.history.HistoryViewModel
import com.paisen.koe.ui.feature.onboarding.OnboardingEffect
import com.paisen.koe.ui.feature.onboarding.OnboardingViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Before
import org.junit.Test

@OptIn(ExperimentalCoroutinesApi::class)
class ViewModelTests {
    private val testDispatcher = StandardTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun onboardingBlocks401AndSavesValidKey() = runTest(testDispatcher) {
        val repo = FakeKoeRepository()
        val cleanup = FakeCleanupProvider(verifyResult = Result.failure(KoeFailure.InvalidApiKey))
        val vm = OnboardingViewModel(repo, cleanup)

        vm.onKeyChanged("gsk_invalid")
        vm.onVerifyAndContinue()
        advanceUntilIdle()
        assertEquals("Invalid Groq key", vm.keyState.value.errorMessage)
        assertNull(repo.getApiKey())

        cleanup.verifyResult = Result.success(Unit)
        vm.onClipboardKeyDetected("gsk_clipboard_key_1234567890")
        vm.onApplyClipboardKey()
        vm.effects.test {
            vm.onVerifyAndContinue()
            advanceUntilIdle()
            assertEquals(OnboardingEffect.ProceedToPermissions, awaitItem())
        }
        assertEquals("gsk_clipboard_key_1234567890", repo.getApiKey())
    }

    @Test
    fun historyFiltersAndRestylesEntries() = runTest(testDispatcher) {
        val repo = FakeKoeRepository()
        val stt = FakeSttProvider()
        val llm = FakeCleanupProvider { req -> "Email: ${req.text}" }
        val pipeline = DictationPipeline(stt, llm)
        val vm = HistoryViewModel(repo, pipeline)

        repo.saveDictation(
            DictationEntry(
                id = 0L,
                rawText = "send invoice",
                cleanedText = "send invoice",
                finalText = "send invoice",
                appPackage = "com.whatsapp",
                appLabel = "WhatsApp",
                styleId = "clean",
                styleName = "Clean",
                sttMs = 200,
                llmMs = 0,
                wordCount = 2,
                isCommandMode = false,
                createdAtEpochMs = 1L,
            ),
        )

        vm.uiState.test {
            awaitItem()
            val populated = awaitItem()
            assertEquals(1, populated.entries.size)
            val entry = populated.entries.first()
            val emailStyle = GroqCatalog.builtInStyles.first { it.id == "email" }
            vm.onRestyle(entry, emailStyle)
            advanceUntilIdle()
            val restyled = expectMostRecentItem()
            assertEquals("Email: send invoice", restyled.entries.first().finalText)
            assertEquals("email", restyled.entries.first().styleId)
        }
    }
}
