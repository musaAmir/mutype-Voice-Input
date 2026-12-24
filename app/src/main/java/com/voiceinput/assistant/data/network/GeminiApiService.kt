package com.voiceinput.assistant.data.network

import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

/** Google Cloud Speech-to-Text. */
interface GeminiApiService {

    @POST("v1/speech:recognize")
    suspend fun transcribeWithGemini(
        @Header("X-Goog-Api-Key") apiKey: String,
        @Body request: GeminiSpeechRequest
    ): GeminiTranscriptionResponse
}

data class GeminiSpeechRequest(
    val config: GeminiRecognitionConfig,
    val audio: GeminiAudioContent
)

data class GeminiRecognitionConfig(
    val languageCode: String,
    val model: String,
    val encoding: String = "LINEAR16",
    val sampleRateHertz: Int = 16000,
    val enableAutomaticPunctuation: Boolean = true
)

data class GeminiAudioContent(
    val content: String // Base64 encoded audio
)

// Google leaves out every field that is empty, so all of these can be missing.

data class GeminiTranscriptionResponse(
    val results: List<GeminiResult>? = null
) {
    /** A longer recording comes back in several parts. */
    fun text(): String = results.orEmpty()
        .mapNotNull { it.alternatives?.firstOrNull()?.transcript?.trim() }
        .filter { it.isNotEmpty() }
        .joinToString(" ")
}

data class GeminiResult(
    val alternatives: List<GeminiAlternative>? = null
)

data class GeminiAlternative(
    val transcript: String? = null
)
