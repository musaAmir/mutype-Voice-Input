package com.voiceinput.assistant.data.network

import com.google.gson.JsonArray
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.voiceinput.assistant.data.model.CustomServer
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig
import com.voiceinput.assistant.data.model.Vocabulary
import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrl
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.Request
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import okio.ByteString.Companion.toByteString
import java.util.Locale

/** How one provider wants a recording, and how it answers. */
interface SpeechApi {
    fun request(wav: ByteArray, config: VoiceInputConfig): Request

    /** The text in an answer. Throws if it isn't an answer this provider gives. */
    fun text(body: String): String
}

fun speechApis(deviceLanguage: () -> String = { Locale.getDefault().language }): Map<Provider, SpeechApi> = mapOf(
    Provider.OPENAI to OpenAiApi,
    Provider.GROQ to WhisperApi { "https://api.groq.com/openai/v1/audio/transcriptions".toHttpUrl() },
    Provider.CUSTOM to WhisperApi { config ->
        CustomServer.endpoint(config.customUrl)
            ?: throw TranscriptionException("Your server's address can't be used.\nCheck it in Settings.", false, true)
    },
    Provider.GEMINI to GeminiApi,
    Provider.ELEVENLABS to ElevenLabsApi,
    Provider.MISTRAL to MistralApi,
    Provider.DEEPGRAM to DeepgramApi,
    Provider.ASSEMBLYAI to AssemblyAiApi,
    Provider.GOOGLE to GoogleCloudApi(deviceLanguage)
)

private val WAV = "audio/wav".toMediaType()
private val JSON = "application/json".toMediaType()

/** The audio goes straight from memory, so no copy of it is left on the phone. */
private fun form(wav: ByteArray, fields: List<Pair<String, String>>, audioField: String = "file"): RequestBody {
    val form = MultipartBody.Builder().setType(MultipartBody.FORM)
    fields.forEach { (name, value) -> form.addFormDataPart(name, value) }
    return form.addFormDataPart(audioField, "recording.wav", wav.toRequestBody(WAV)).build()
}



private fun parse(body: String): JsonObject = JsonParser.parseString(body).asJsonObject

/** Most providers answer with the text in a field called "text". */
private fun plainText(body: String): String = parse(body).get("text").asString

private fun json(vararg fields: Pair<String, Any?>): JsonObject = JsonObject().apply {
    for ((name, value) in fields) {
        when (value) {
            null -> Unit
            is String -> addProperty(name, value)
            is Number -> addProperty(name, value)
            is Boolean -> addProperty(name, value)
            is JsonObject -> add(name, value)
            is List<*> -> add(name, JsonArray().apply {
                value.forEach { if (it is JsonObject) add(it) else add(it.toString()) }
            })
            else -> throw IllegalArgumentException(name)
        }
    }
}

/** https://developers.openai.com/api/docs/guides/speech-to-text */
private object OpenAiApi : SpeechApi {
    override fun request(wav: ByteArray, config: VoiceInputConfig): Request {
        val fields = mutableListOf("model" to config.model.id, "response_format" to "json")
        config.languages.forEach { fields += "languages[]" to it }
        config.vocabulary.forEach { fields += "keywords[]" to it }
        return Request.Builder()
            .url("https://api.openai.com/v1/audio/transcriptions")
            .header("Authorization", "Bearer ${config.apiKey}")
            .post(form(wav, fields))
            .build()
    }

    override fun text(body: String) = plainText(body)
}

/** OpenAI's older format, which Groq and most servers that people run themselves use. */
private class WhisperApi(private val url: (VoiceInputConfig) -> HttpUrl) : SpeechApi {
    override fun request(wav: ByteArray, config: VoiceInputConfig): Request {
        val model = if (config.model.provider == Provider.CUSTOM) config.customModel else config.model.id
        val fields = mutableListOf("response_format" to "json", "temperature" to "0")
        if (model.isNotBlank()) fields += "model" to model.trim()
        // Takes one language at most. Several mean that the model has to detect it.
        config.languages.singleOrNull()?.let { fields += "language" to it }
        Vocabulary.asPrompt(config.vocabulary).takeIf { it.isNotEmpty() }?.let { fields += "prompt" to it }

        val request = Request.Builder().url(url(config)).post(form(wav, fields))
        if (config.apiKey.isNotEmpty()) request.header("Authorization", "Bearer ${config.apiKey}")
        return request.build()
    }

    override fun text(body: String) = plainText(body)
}

/** https://ai.google.dev/gemini-api/docs/speech-to-text */
private object GeminiApi : SpeechApi {
    override fun request(wav: ByteArray, config: VoiceInputConfig): Request {
        val languages = Languages.forProvider(config.languages, Provider.GEMINI)
            .map { if (it.code == "no") "nb-NO" else it.region }
        val body = json(
            "model" to config.model.id,
            // Google keeps requests for later use unless told not to.
            "store" to false,
            "input" to listOf(json("type" to "audio", "data" to wav.toByteString().base64(), "mime_type" to "audio/wav")),
            "generation_config" to json(
                "transcription_config" to json(
                    "language_codes" to languages,
                    "custom_vocabulary" to config.vocabulary.ifEmpty { null }
                )
            )
        )
        return Request.Builder()
            .url("https://generativelanguage.googleapis.com/v1beta/interactions")
            .header("X-Goog-Api-Key", config.apiKey)
            .post(body.toString().toRequestBody(JSON))
            .build()
    }

    override fun text(body: String): String = parse(body).getAsJsonArray("steps")
        .map { it.asJsonObject }
        .filter { it.get("type")?.asString == "model_output" }
        .flatMap { it.getAsJsonArray("content") ?: JsonArray() }
        .map { it.asJsonObject }
        .filter { it.get("type")?.asString == "text" }
        .joinToString("") { it.get("text")?.asString.orEmpty() }
}

/** https://elevenlabs.io/docs/api-reference/speech-to-text/convert */
private object ElevenLabsApi : SpeechApi {
    override fun request(wav: ByteArray, config: VoiceInputConfig): Request {
        val fields = mutableListOf(
            "model_id" to config.model.id,
            // Without this, "(laughter)" and the like end up in the text.
            "tag_audio_events" to "false"
        )
        config.languages.firstOrNull()?.let { fields += "language_code" to it }
        config.languages.drop(1).forEach { fields += "secondary_language_codes" to it }
        config.vocabulary
            .filter { it.length < 50 && it.split(' ').size <= 5 }
            .forEach { fields += "keyterms" to it }
        return Request.Builder()
            .url("https://api.elevenlabs.io/v1/speech-to-text")
            .header("xi-api-key", config.apiKey)
            .post(form(wav, fields))
            .build()
    }

    override fun text(body: String) = plainText(body)
}

/** https://docs.mistral.ai/studio/audio/speech-to-text/transcribe-files */
private object MistralApi : SpeechApi {
    override fun request(wav: ByteArray, config: VoiceInputConfig): Request {
        val fields = mutableListOf("model" to config.model.id)
        when (config.languages.size) {
            1 -> fields += "language" to config.languages.single()
            // Hindi can't be one of several.
            in 2..5 -> if ("hi" !in config.languages) config.languages.forEach { fields += "languages" to it }
        }
        config.vocabulary.forEach { fields += "context_bias" to it }
        return Request.Builder()
            .url("https://api.mistral.ai/v1/audio/transcriptions")
            .header("Authorization", "Bearer ${config.apiKey}")
            .post(form(wav, fields))
            .build()
    }

    override fun text(body: String) = plainText(body)
}

/** https://developers.deepgram.com/docs/nova-3-language-prompting */
private object DeepgramApi : SpeechApi {
    override fun request(wav: ByteArray, config: VoiceInputConfig): Request {
        val url = "https://api.deepgram.com/v1/listen".toHttpUrl().newBuilder()
            .addQueryParameter("model", config.model.id)
            .addQueryParameter("language", "multi")
            .addQueryParameter("smart_format", "true")
        config.languages.forEach { url.addQueryParameter("language_hint", it) }
        // At most 500 tokens in all. Deepgram advises 20 to 50 words.
        config.vocabulary.take(50).forEach { url.addQueryParameter("keyterm", it) }
        return Request.Builder()
            .url(url.build())
            .header("Authorization", "Token ${config.apiKey}")
            .post(wav.toRequestBody(WAV))
            .build()
    }

    override fun text(body: String): String = parse(body)
        .getAsJsonObject("results")
        .getAsJsonArray("channels").first().asJsonObject
        .getAsJsonArray("alternatives").firstOrNull()?.asJsonObject
        ?.get("transcript")?.asString.orEmpty()
}

/** https://www.assemblyai.com/docs/sync-stt/getting-started/transcribe-a-short-audio-file */
private object AssemblyAiApi : SpeechApi {
    override fun request(wav: ByteArray, config: VoiceInputConfig): Request {
        val settings = json(
            "language_codes" to Languages.forProvider(config.languages, Provider.ASSEMBLYAI)
                .map { it.code }.ifEmpty { null },
            "keyterms_prompt" to config.vocabulary.ifEmpty { null }
        )
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
        if (settings.size() > 0) {
            form.addFormDataPart("config", null, settings.toString().toRequestBody(JSON))
        }
        form.addFormDataPart("audio", "recording.wav", wav.toRequestBody(WAV))
        return Request.Builder()
            .url("https://sync.assemblyai.com/v1/transcribe")
            .header("Authorization", config.apiKey)
            .header("X-AAI-Model", config.model.id)
            .post(form.build())
            .build()
    }

    override fun text(body: String) = plainText(body)
}

/** https://docs.cloud.google.com/speech-to-text/docs/v1 */
private class GoogleCloudApi(private val deviceLanguage: () -> String) : SpeechApi {
    override fun request(wav: ByteArray, config: VoiceInputConfig): Request {
        val language = Languages.forGoogle(config.languages, deviceLanguage())
        val body = json(
            "config" to json(
                "encoding" to "LINEAR16",
                "sampleRateHertz" to 16_000,
                "languageCode" to language.region,
                // Google has no "latest_long" for these.
                "model" to if (language.code in setOf("zh", "fa")) "default" else "latest_long",
                "enableAutomaticPunctuation" to true,
                "speechContexts" to
                    if (config.vocabulary.isEmpty()) null else listOf(json("phrases" to config.vocabulary.map { it.take(100) }))
            ),
            "audio" to json("content" to wav.toByteString().base64())
        )
        return Request.Builder()
            .url("https://speech.googleapis.com/v1/speech:recognize")
            .header("X-Goog-Api-Key", config.apiKey)
            .post(body.toString().toRequestBody(JSON))
            .build()
    }

    /** A longer recording comes back in several parts. Google leaves out everything that is empty. */
    override fun text(body: String): String = (parse(body).getAsJsonArray("results") ?: JsonArray())
        .mapNotNull { part ->
            part.asJsonObject.getAsJsonArray("alternatives")?.firstOrNull()
                ?.asJsonObject?.get("transcript")?.asString?.trim()
        }
        .filter { it.isNotEmpty() }
        .joinToString(" ")
}
