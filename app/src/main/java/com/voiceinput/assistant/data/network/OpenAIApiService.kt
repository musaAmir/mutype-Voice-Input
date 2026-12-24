package com.voiceinput.assistant.data.network

import okhttp3.RequestBody
import retrofit2.http.Body
import retrofit2.http.Header
import retrofit2.http.POST

interface OpenAIApiService {

    @POST("v1/audio/transcriptions")
    suspend fun transcribe(
        @Header("Authorization") authorization: String,
        @Body body: RequestBody
    ): TranscriptionResponse
}

data class TranscriptionResponse(
    val text: String?
)
