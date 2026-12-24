package com.voiceinput.assistant.data.network

import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig
import java.io.IOException
import java.net.SocketTimeoutException

/** Turns a WAV recording into text. */
interface Transcriber {

    /** Throws [TranscriptionException] with a message that can be shown as it is. */
    suspend fun transcribe(wav: ByteArray, config: VoiceInputConfig): String
}

class TranscriptionException(
    override val message: String,
    /** Whether sending the same recording again may work. */
    val canRetry: Boolean
) : IOException(message)

/** The form fields that OpenAI and Groq want beside the audio. */
object TranscriptionFields {

    fun forConfig(config: VoiceInputConfig): List<Pair<String, String>> {
        val fields = mutableListOf(
            "model" to config.model.id,
            "response_format" to "json"
        )
        if (config.model == AIModel.GPT_TRANSCRIBE) {
            // Takes every language that may be spoken, in a field that older models don't have.
            config.languages.forEach { fields += "languages[]" to it }
        } else {
            // Takes one language at most. Several mean that the model has to detect it.
            config.languages.singleOrNull()?.let { fields += "language" to it }
            fields += "temperature" to config.temperature.toString()
        }
        return fields
    }
}

/**
 * Explains a failed request in two short lines. The provider's own message is left out,
 * because it can repeat part of the API key.
 */
object TranscriptionErrors {

    fun forStatus(provider: Provider, status: Int): TranscriptionException {
        val name = provider.displayName
        return when (status) {
            400 -> TranscriptionException("$name didn't accept the request.\nCheck the key and model in Settings.", false)
            401, 403 -> TranscriptionException("$name didn't accept the API key.\nCheck it in Settings.", false)
            404 -> TranscriptionException("$name no longer has this model.\nChoose another in Settings.", false)
            413 -> TranscriptionException("The recording is too long for $name.", false)
            429 -> TranscriptionException("$name's limit or credit is used up.", true)
            else -> TranscriptionException("$name has a problem right now.", status == 408 || status >= 500)
        }
    }

    fun forFailure(provider: Provider, failure: Exception): TranscriptionException = when (failure) {
        is TranscriptionException -> failure
        is SocketTimeoutException -> TranscriptionException("${provider.displayName} took too long to answer.", true)
        is IOException -> TranscriptionException("Couldn't reach ${provider.displayName}.", true)
        else -> TranscriptionException("${provider.displayName} gave an answer that can't be read.", true)
    }
}
