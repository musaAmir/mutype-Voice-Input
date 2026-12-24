package com.voiceinput.assistant.data.network

import com.google.gson.JsonParser
import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig
import okhttp3.Request
import okio.Buffer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

/** The expected requests are the ones in each provider's own documentation, December 2026. */
class SpeechApiTest {

    private val apis = speechApis(deviceLanguage = { "sv" })
    private val wav = byteArrayOf(1, 2, 3)
    private val words = listOf("Amir", "Alder Creek Design")

    private fun config(model: AIModel, vararg languages: String, vocabulary: List<String> = words) =
        VoiceInputConfig("secret", model, languages.toList(), vocabulary, "https://my.server", "my-model")

    private fun request(config: VoiceInputConfig) =
        apis.getValue(config.model.provider).request(wav, config)

    private fun text(provider: Provider, body: String) = apis.getValue(provider).text(body)

    private fun Request.sent() = Buffer().also { body!!.writeTo(it) }.readUtf8()

    /** Name and value of each part of a form, except the audio. */
    private fun Request.fields(): List<Pair<String, String>> =
        Regex("""form-data; name="([^"]+)"\r\n(?:Content-[^\r]+\r\n)*\r\n(.*?)\r\n--""", RegexOption.DOT_MATCHES_ALL)
            .findAll(sent()).map { it.groupValues[1] to it.groupValues[2] }.toList()

    private fun Request.assertHasAudio(field: String) =
        assertTrue(sent(), "name=\"$field\"; filename=\"recording.wav\"\r\nContent-Type: audio/wav" in sent())

    private fun json(text: String) = JsonParser.parseString(text)

    @Test
    fun openAI() {
        val request = request(config(AIModel.GPT_TRANSCRIBE, "en", "sv"))

        assertEquals("https://api.openai.com/v1/audio/transcriptions", request.url.toString())
        assertEquals("Bearer secret", request.header("Authorization"))
        assertEquals(
            listOf(
                "model" to "gpt-transcribe", "response_format" to "json",
                "languages[]" to "en", "languages[]" to "sv",
                "keywords[]" to "Amir", "keywords[]" to "Alder Creek Design"
            ),
            request.fields()
        )
        request.assertHasAudio("file")
        assertEquals("Hej", text(Provider.OPENAI, """{"text":"Hej","languages":[{"code":"sv"}]}"""))
    }

    @Test
    fun groq() {
        val base = listOf("response_format" to "json", "temperature" to "0", "model" to "whisper-large-v3")
        val request = request(config(AIModel.GROQ_WHISPER_LARGE_V3, "sv"))

        assertEquals("https://api.groq.com/openai/v1/audio/transcriptions", request.url.toString())
        assertEquals("Bearer secret", request.header("Authorization"))
        assertEquals(base + ("language" to "sv") + ("prompt" to "Amir, Alder Creek Design"), request.fields())
        request.assertHasAudio("file")
        // Whisper takes one language, so with several it has to find out by itself.
        assertEquals(base, request(config(AIModel.GROQ_WHISPER_LARGE_V3, "en", "sv", vocabulary = emptyList())).fields())
        assertEquals(" Hej", text(Provider.GROQ, """{"text":" Hej","x_groq":{"id":"1"}}"""))
    }

    @Test
    fun `own server`() {
        val request = request(config(AIModel.CUSTOM, "sv"))
        assertEquals("https://my.server/v1/audio/transcriptions", request.url.toString())
        assertTrue(("model" to "my-model") in request.fields())

        val open = request(config(AIModel.CUSTOM).copy(apiKey = "", customModel = " "))
        assertNull(open.header("Authorization"))
        assertFalse(open.fields().any { it.first == "model" })

        val refused = assertThrows(TranscriptionException::class.java) {
            request(config(AIModel.CUSTOM).copy(customUrl = "http://example.com"))
        }
        assertTrue(refused.inSettings)
    }

    @Test
    fun gemini() {
        val request = request(config(AIModel.GEMINI_TRANSCRIBE, "en", "no", "sv"))

        assertEquals("https://generativelanguage.googleapis.com/v1beta/interactions", request.url.toString())
        assertEquals("secret", request.header("X-Goog-Api-Key"))
        assertEquals(
            json(
                """{"model":"gemini-transcribe-1","store":false,
                "input":[{"type":"audio","data":"AQID","mime_type":"audio/wav"}],
                "generation_config":{"transcription_config":{
                "language_codes":["en-US","nb-NO","sv-SE"],"custom_vocabulary":["Amir","Alder Creek Design"]}}}"""
            ),
            json(request.sent())
        )
        // Gemini doesn't list Persian. Naming only English would work against it.
        assertTrue("\"language_codes\":[]" in request(config(AIModel.GEMINI_TRANSCRIBE, "en", "fa")).sent())
        assertEquals(
            "Hello world",
            text(
                Provider.GEMINI,
                """{"status":"completed","steps":[{"type":"thought"},{"type":"model_output","content":[
                {"type":"text","text":"Hello "},{"type":"text","text":"world","annotations":[]}]}]}"""
            )
        )
        assertEquals("", text(Provider.GEMINI, """{"status":"completed","steps":[]}"""))
    }

    @Test
    fun elevenLabs() {
        val request = request(
            config(AIModel.SCRIBE_V3, "en", "sv", "de", vocabulary = words + "one two three four five six" + "x".repeat(50))
        )

        assertEquals("https://api.elevenlabs.io/v1/speech-to-text", request.url.toString())
        assertEquals("secret", request.header("xi-api-key"))
        assertEquals(
            listOf(
                "model_id" to "scribe_v3", "tag_audio_events" to "false",
                "language_code" to "en", "secondary_language_codes" to "sv", "secondary_language_codes" to "de",
                "keyterms" to "Amir", "keyterms" to "Alder Creek Design"
            ),
            request.fields()
        )
        request.assertHasAudio("file")
        assertEquals("Hej", text(Provider.ELEVENLABS, """{"language_code":"swe","text":"Hej","words":[]}"""))
    }

    @Test
    fun mistral() {
        fun languages(vararg codes: String) =
            request(config(AIModel.VOXTRAL_MINI_TRANSCRIBE, *codes)).fields().filter { "language" in it.first }

        val request = request(config(AIModel.VOXTRAL_MINI_TRANSCRIBE, "sv"))
        assertEquals("https://api.mistral.ai/v1/audio/transcriptions", request.url.toString())
        assertEquals("Bearer secret", request.header("Authorization"))
        assertEquals(
            listOf(
                "model" to "voxtral-mini-transcribe-3", "language" to "sv",
                "context_bias" to "Amir", "context_bias" to "Alder Creek Design"
            ),
            request.fields()
        )
        request.assertHasAudio("file")
        assertEquals(listOf("languages" to "en", "languages" to "sv"), languages("en", "sv"))
        // Mistral refuses more than five, and Hindi together with others.
        assertEquals(emptyList<Any>(), languages("ar", "da", "de", "en", "fr", "sv"))
        assertEquals(emptyList<Any>(), languages("en", "hi"))
        assertEquals(listOf("language" to "hi"), languages("hi"))
        assertEquals("Hej", text(Provider.MISTRAL, """{"model":"voxtral","text":"Hej","language":null}"""))
    }

    @Test
    fun deepgram() {
        val request = request(config(AIModel.NOVA_3, "en", "sv"))

        assertEquals(
            "https://api.deepgram.com/v1/listen?model=nova-3&language=multi&smart_format=true" +
                "&language_hint=en&language_hint=sv&keyterm=Amir&keyterm=Alder%20Creek%20Design",
            request.url.toString()
        )
        assertEquals("Token secret", request.header("Authorization"))
        assertEquals("audio/wav", request.body!!.contentType().toString())
        assertEquals(3, request.body!!.contentLength())
        assertEquals(
            "Hej då",
            text(Provider.DEEPGRAM, """{"results":{"channels":[{"alternatives":[{"transcript":"Hej då"}]}]}}""")
        )
        assertEquals("", text(Provider.DEEPGRAM, """{"results":{"channels":[{"alternatives":[{"transcript":""}]}]}}"""))
    }

    @Test
    fun assemblyAI() {
        val request = request(config(AIModel.UNIVERSAL, "en", "sv"))

        assertEquals("https://sync.assemblyai.com/v1/transcribe", request.url.toString())
        assertEquals("secret", request.header("Authorization"))
        assertEquals("universal-3-6-pro", request.header("X-AAI-Model"))
        val (name, settings) = request.fields().single()
        assertEquals("config", name)
        assertEquals(
            json("""{"language_codes":["en","sv"],"keyterms_prompt":["Amir","Alder Creek Design"]}"""),
            json(settings)
        )
        request.assertHasAudio("audio")
        // Polish isn't among its languages, and nothing to say means no settings at all.
        assertTrue(request(config(AIModel.UNIVERSAL, "en", "pl", vocabulary = emptyList())).fields().isEmpty())
        assertEquals("Hej", text(Provider.ASSEMBLYAI, """{"text":"Hej"}"""))
    }

    @Test
    fun googleCloud() {
        val request = request(config(AIModel.GEMINI_SPEECH, "en", "sv"))

        assertEquals("https://speech.googleapis.com/v1/speech:recognize", request.url.toString())
        assertEquals("secret", request.header("X-Goog-Api-Key"))
        assertEquals(
            json(
                """{"config":{"encoding":"LINEAR16","sampleRateHertz":16000,"languageCode":"sv-SE",
                "model":"latest_long","enableAutomaticPunctuation":true,
                "speechContexts":[{"phrases":["Amir","Alder Creek Design"]}]},"audio":{"content":"AQID"}}"""
            ),
            json(request.sent())
        )
        assertEquals(
            "First part. Second part.",
            text(
                Provider.GOOGLE,
                """{"results":[{"alternatives":[{"transcript":"First part."}]},{"languageCode":"sv-se"},
                {"alternatives":[{"transcript":" Second part."}]}]}"""
            )
        )
        assertEquals("", text(Provider.GOOGLE, "{}"))
    }

    @Test
    fun `every provider has a model and never gets its key in the address`() {
        for (provider in Provider.entries) {
            for (model in provider.models.also { assertTrue(provider.name, it.isNotEmpty()) }) {
                val url = request(config(model, "sv")).url
                assertFalse("$url", "secret" in "$url")
                assertTrue("$url", url.isHttps)
            }
        }
    }
}
