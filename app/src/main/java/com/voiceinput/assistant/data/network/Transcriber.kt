package com.voiceinput.assistant.data.network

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
    val canRetry: Boolean,
    /** Whether it has to be put right in Settings. */
    val inSettings: Boolean = false
) : IOException(message)

/**
 * Explains a failed request in two short lines. The provider's own message is left out,
 * because it can repeat part of the API key.
 */
object TranscriptionErrors {

    fun forStatus(provider: Provider, status: Int): TranscriptionException {
        val name = provider.displayName
        return when (status) {
            400, 422 -> TranscriptionException("$name didn't accept the request.\nCheck the key and model in Settings.", false, true)
            401, 403 -> TranscriptionException("$name didn't accept the API key.\nCheck it in Settings.", false, true)
            402 -> TranscriptionException("Your credit at ${provider.nameInside} is used up.", true)
            404 -> TranscriptionException(
                if (provider == Provider.CUSTOM) "$name has nothing at this address.\nCheck it in Settings."
                else "$name no longer has this model.\nChoose another in Settings.",
                false, true
            )
            413 -> TranscriptionException("The recording is too long for ${provider.nameInside}.", false)
            429 -> TranscriptionException("$name's limit or credit is used up.", true)
            in 300..399 -> TranscriptionException("$name sent the request on to another address.\nCheck it in Settings.", false, true)
            else -> TranscriptionException("$name has a problem right now.", status == 408 || status >= 500)
        }
    }

    fun forFailure(provider: Provider, failure: Exception): TranscriptionException = when (failure) {
        is TranscriptionException -> failure
        is SocketTimeoutException -> TranscriptionException("${provider.displayName} took too long to answer.", true)
        is IOException -> TranscriptionException("Couldn't reach ${provider.nameInside}.", true)
        else -> TranscriptionException("${provider.displayName} gave an answer that can't be read.", true)
    }
}
