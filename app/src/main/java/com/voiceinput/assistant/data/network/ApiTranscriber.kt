package com.voiceinput.assistant.data.network

import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.suspendCancellableCoroutine
import okhttp3.Call
import okhttp3.Callback
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.Response
import java.io.IOException
import java.util.concurrent.TimeUnit
import kotlin.coroutines.resume
import kotlin.coroutines.resumeWithException

class ApiTranscriber(
    private val client: OkHttpClient = defaultClient(),
    private val apis: Map<Provider, SpeechApi> = speechApis()
) : Transcriber {

    override suspend fun transcribe(wav: ByteArray, config: VoiceInputConfig): String {
        val provider = config.model.provider
        try {
            val api = apis.getValue(provider)
            val (status, body) = client.send(api.request(wav, config))
            if (status !in 200..299) throw TranscriptionErrors.forStatus(provider, status)
            return api.text(body).trim()
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            throw TranscriptionErrors.forFailure(provider, e)
        }
    }

    companion object {
        fun defaultClient(): OkHttpClient = OkHttpClient.Builder()
            // The default of 10 seconds is too short for longer recordings.
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(90, TimeUnit.SECONDS)
            // A redirect could take a key and a recording to somewhere else.
            .followRedirects(false)
            .build()
    }
}

/** Sends the request, and stops it if the coroutine is cancelled. */
private suspend fun OkHttpClient.send(request: Request): Pair<Int, String> =
    suspendCancellableCoroutine { continuation ->
        val call = newCall(request)
        continuation.invokeOnCancellation { call.cancel() }
        call.enqueue(object : Callback {
            override fun onFailure(call: Call, e: IOException) = continuation.resumeWithException(e)

            override fun onResponse(call: Call, response: Response) {
                try {
                    val answer = response.use { it.code to it.body.string() }
                    continuation.resume(answer)
                } catch (e: IOException) {
                    continuation.resumeWithException(e)
                }
            }
        })
    }
