package com.paisen.koe

import com.paisen.koe.data.remote.GroqApiClient
import com.paisen.koe.domain.provider.CleanupRequest
import com.paisen.koe.domain.provider.GroqCatalog
import com.paisen.koe.domain.provider.KoeFailure
import kotlinx.coroutines.test.runTest
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class GroqApiClientTest {
    private lateinit var server: MockWebServer
    private lateinit var client: GroqApiClient

    @Before
    fun setUp() {
        server = MockWebServer()
        server.start()
        client = GroqApiClient(
            keyProvider = { "gsk_test_key_1234567890" },
            baseUrl = server.url("/openai/v1").toString(),
        )
    }

    @After
    fun tearDown() {
        server.shutdown()
    }

    @Test
    fun verifyApiKeyHandles200And401() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("""{"data":[]}"""))
        val ok = client.verifyApiKey("gsk_valid")
        assertTrue(ok.isSuccess)
        val req1 = server.takeRequest()
        assertEquals("/openai/v1/models", req1.path)
        assertEquals("Bearer gsk_valid", req1.getHeader("Authorization"))

        server.enqueue(MockResponse().setResponseCode(401).setBody("""{"error":{"message":"Invalid"}}"""))
        val bad = client.verifyApiKey("gsk_bad")
        assertTrue(bad.exceptionOrNull() is KoeFailure.InvalidApiKey)
    }

    @Test
    fun transcribeSendsMultipartFormAndParsesText() = runTest {
        server.enqueue(MockResponse().setResponseCode(200).setBody("Hello Koe world\n"))
        val res = client.transcribe(
            audioBytes = byteArrayOf(10, 20, 30),
            fileName = "dictation.wav",
            mimeType = "audio/wav",
            model = GroqCatalog.DEFAULT_STT_MODEL,
            selectedLanguages = setOf("en"),
            dictionaryTerms = listOf("Koe", "Praveen"),
        ).getOrThrow()

        assertEquals("Hello Koe world", res.rawText)
        val recorded = server.takeRequest()
        assertEquals("/openai/v1/audio/transcriptions", recorded.path)
        val bodyText = recorded.body.readUtf8()
        assertTrue(bodyText.contains("whisper-large-v3"))
        assertFalse(bodyText.contains("whisper-large-v3-turbo"))
        assertTrue(bodyText.contains("Koe, Praveen"))
        assertTrue(bodyText.contains("name=\"language\""))

        server.enqueue(MockResponse().setResponseCode(200).setBody("naanu barthini\n"))
        client.transcribe(
            audioBytes = byteArrayOf(10, 20, 30),
            fileName = "dictation.wav",
            mimeType = "audio/wav",
            model = GroqCatalog.DEFAULT_STT_MODEL,
            selectedLanguages = setOf("auto", "kanglish"),
            dictionaryTerms = emptyList(),
        ).getOrThrow()
        val multiBody = server.takeRequest().body.readUtf8()
        assertFalse(multiBody.contains("name=\"language\""))
        assertTrue(multiBody.contains("Kanglish in Roman script"))

        server.enqueue(MockResponse().setResponseCode(200).setBody("नमस्ते\n"))
        client.transcribe(
            audioBytes = byteArrayOf(10, 20, 30),
            fileName = "dictation.wav",
            mimeType = "audio/wav",
            model = GroqCatalog.DEFAULT_STT_MODEL,
            selectedLanguages = setOf("hi", "kn"),
            dictionaryTerms = emptyList(),
        ).getOrThrow()
        val hiKnBody = server.takeRequest().body.readUtf8()
        assertFalse(hiKnBody.contains("name=\"language\""))
        assertTrue(hiKnBody.contains("name=\"prompt\""))
        assertTrue(hiKnBody.contains("हिंदी"))
        assertTrue(hiKnBody.contains("ಕನ್ನಡ"))
    }

    @Test
    fun cleanupSendsChatCompletionAndHandlesErrors() = runTest {
        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"choices":[{"message":{"role":"assistant","content":"Meet at 6."}}]}""",
            ),
        )
        val style = GroqCatalog.builtInStyles.first { it.id == "clean" }
        val result = client.cleanup(
            CleanupRequest(
                text = "Meet at 5, actually 6",
                style = style,
                model = GroqCatalog.DEFAULT_CLEANUP_MODEL,
            ),
        ).getOrThrow()
        assertEquals("Meet at 6.", result.cleanedText)
        server.takeRequest()

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"choices":[{"message":{"role":"assistant","content":"naanu barthini"}}]}""",
            ),
        )
        val kanglishResult = client.cleanup(
            CleanupRequest(
                text = "ನಾನು ಬರ್ತೀನಿ",
                style = style,
                model = GroqCatalog.DEFAULT_CLEANUP_MODEL,
                selectedLanguages = setOf("auto", "kanglish"),
            ),
        ).getOrThrow()
        assertEquals("naanu barthini", kanglishResult.cleanedText)
        val reqBody = server.takeRequest().body.readUtf8()
        assertTrue(reqBody.contains("openai/gpt-oss-120b"))
        assertTrue(reqBody.contains("Kanglish"))

        server.enqueue(
            MockResponse().setResponseCode(200).setBody(
                """{"choices":[{"message":{"role":"assistant","content":"नमस्ते ನಮಸ್ಕಾರ"}}]}""",
            ),
        )
        client.cleanup(
            CleanupRequest(
                text = "नमस्ते ನಮಸ್ಕಾರ",
                style = style,
                model = GroqCatalog.DEFAULT_CLEANUP_MODEL,
                selectedLanguages = setOf("hi", "kn"),
            ),
        ).getOrThrow()
        val hiKnReqBody = server.takeRequest().body.readUtf8()
        assertTrue(hiKnReqBody.contains("Hindi (Devanagari script)"))
        assertTrue(hiKnReqBody.contains("Kannada (Kannada script)"))

        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"error":{"message":"boom"}}"""))
        val failure = client.cleanup(
            CleanupRequest(text = "hi", style = style, model = GroqCatalog.DEFAULT_CLEANUP_MODEL),
        )
        assertTrue(failure.exceptionOrNull() is KoeFailure.ServerError)
    }
}
