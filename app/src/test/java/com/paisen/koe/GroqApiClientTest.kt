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
            languageCode = "en",
            dictionaryTerms = listOf("Koe", "Praveen"),
        ).getOrThrow()

        assertEquals("Hello Koe world", res.rawText)
        val recorded = server.takeRequest()
        assertEquals("/openai/v1/audio/transcriptions", recorded.path)
        val bodyText = recorded.body.readUtf8()
        assertTrue(bodyText.contains("whisper-large-v3-turbo"))
        assertTrue(bodyText.contains("Koe, Praveen"))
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

        server.enqueue(MockResponse().setResponseCode(500).setBody("""{"error":{"message":"boom"}}"""))
        val failure = client.cleanup(
            CleanupRequest(text = "hi", style = style, model = GroqCatalog.DEFAULT_CLEANUP_MODEL),
        )
        assertTrue(failure.exceptionOrNull() is KoeFailure.ServerError)
    }
}
