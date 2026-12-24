package com.voiceinput.assistant.data.network

import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig
import com.voiceinput.assistant.waitUntil
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException
import java.util.concurrent.TimeUnit

class ApiTranscriberTest {

    private val server = MockWebServer()
    private val client = ApiTranscriber.defaultClient()

    @Before
    fun start() = server.start()

    @After
    fun stop() = server.close()

    private fun config() =
        VoiceInputConfig("secret", AIModel.CUSTOM, customUrl = "http://127.0.0.1:${server.port}")

    private fun transcribe(client: OkHttpClient = this.client) =
        runBlocking { ApiTranscriber(client).transcribe(byteArrayOf(1), config()) }

    private fun failure(client: OkHttpClient = this.client) =
        assertThrows(TranscriptionException::class.java) { transcribe(client) }

    @Test
    fun `sends the recording and gives the text without spaces around it`() {
        server.enqueue(MockResponse(body = """{"text":" Hej på dig. \n"}"""))

        assertEquals("Hej på dig.", transcribe())
        assertEquals("/v1/audio/transcriptions", server.takeRequest().url.encodedPath)
    }

    @Test
    fun `an answer that isn't what was expected is an error that says so`() {
        for (body in listOf("", "{}", "[]", "null", "<html>Welcome</html>", """{"text":null}""", """{"text":{}}""")) {
            server.enqueue(MockResponse(body = body))
            assertEquals(body, "Your own server gave an answer that can't be read.", failure().message)
        }
    }

    @Test
    fun `no provider's answer can crash the app`() {
        val apis = speechApis()
        for ((provider, api) in apis) for (body in listOf("", "[]", "1", "<p>", """{"text":5,"steps":{},"results":7}""")) {
            try {
                api.text(body)
            } catch (e: Exception) {
                assertTrue(TranscriptionErrors.forFailure(provider, e).message.isNotEmpty())
            }
        }
    }

    @Test
    fun `errors say what to do`() {
        fun error(status: Int) = TranscriptionErrors.forStatus(Provider.GROQ, status)

        for (status in listOf(402, 429, 500, 503)) assertTrue("$status", error(status).canRetry)
        for (status in listOf(302, 400, 401, 403, 404, 413, 422)) assertFalse("$status", error(status).canRetry)
        for (status in listOf(302, 400, 401, 403, 404, 422)) assertTrue("$status", error(status).inSettings)
        for (status in listOf(402, 413, 429, 500)) assertFalse("$status", error(status).inSettings)

        server.enqueue(MockResponse(code = 401, body = "Wrong key: secret"))
        assertFalse("secret" in failure().message)
    }

    @Test
    fun `a redirect never takes the key and the recording along`() {
        server.enqueue(MockResponse.Builder().code(307).addHeader("Location", server.url("/elsewhere")).build())

        failure()
        assertEquals(1, server.requestCount)
    }

    @Test
    fun `network errors can be retried and don't repeat the technical text`() {
        val offline = TranscriptionErrors.forFailure(Provider.OPENAI, UnknownHostException("Bearer sk-secret"))
        assertEquals("Couldn't reach OpenAI.", offline.message)
        assertTrue(offline.canRetry)

        val slow = TranscriptionErrors.forFailure(Provider.OPENAI, SocketTimeoutException("timeout"))
        assertEquals("OpenAI took too long to answer.", slow.message)
        assertTrue(slow.canRetry)
    }

    @Test
    fun `cancelling stops the request`() = runBlocking {
        server.enqueue(MockResponse.Builder().body("""{"text":"late"}""").headersDelay(20, TimeUnit.SECONDS).build())
        val job = launch(Dispatchers.Default) { ApiTranscriber(client).transcribe(byteArrayOf(1), config()) }
        waitUntil("request sent") { server.requestCount == 1 }

        job.cancelAndJoin()

        waitUntil("request stopped") { client.dispatcher.runningCallsCount() == 0 }
    }
}
