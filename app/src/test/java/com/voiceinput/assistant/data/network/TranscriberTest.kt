package com.voiceinput.assistant.data.network

import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.net.SocketTimeoutException
import java.net.UnknownHostException

class TranscriberTest {

    private fun fields(model: AIModel, vararg languages: String) =
        TranscriptionFields.forConfig(VoiceInputConfig("key", model, languages.toList(), 0.3f))

    @Test
    fun `GPT-Transcribe gets every language, and none of the older fields`() {
        assertEquals(
            listOf(
                "model" to "gpt-transcribe",
                "response_format" to "json",
                "languages[]" to "en",
                "languages[]" to "sv"
            ),
            fields(AIModel.GPT_TRANSCRIBE, "en", "sv")
        )
    }

    @Test
    fun `other models get one language, or detect it`() {
        val model = AIModel.GROQ_WHISPER_LARGE_V3_TURBO
        val base = listOf("model" to "whisper-large-v3-turbo", "response_format" to "json")
        val temperature = "temperature" to "0.3"

        assertEquals(base + ("language" to "sv") + temperature, fields(model, "sv"))
        assertEquals(base + temperature, fields(model, "en", "sv"))
        assertEquals(base + temperature, fields(model))
    }

    @Test
    fun `only errors that may pass can be retried`() {
        fun canRetry(status: Int) = TranscriptionErrors.forStatus(Provider.GROQ, status).canRetry

        listOf(429, 500, 503).forEach { assertTrue("$it", canRetry(it)) }
        listOf(400, 401, 403, 404, 413).forEach { assertFalse("$it", canRetry(it)) }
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
    fun `joins all parts of Google's answer and accepts an empty one`() {
        fun part(text: String?) = GeminiResult(listOf(GeminiAlternative(text)))

        assertEquals(
            "First part. Second part.",
            GeminiTranscriptionResponse(listOf(part("First part."), GeminiResult(null), part(" Second part."))).text()
        )
        assertEquals("", GeminiTranscriptionResponse(null).text())
    }
}
