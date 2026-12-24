package com.voiceinput.assistant.data.network

import android.util.Base64
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig
import kotlinx.coroutines.CancellationException
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import java.util.Locale
import javax.inject.Inject
import javax.inject.Singleton

@Singleton
class ApiTranscriber @Inject constructor(
    private val openAI: OpenAIApiService,
    private val groq: GroqApiService,
    private val google: GeminiApiService
) : Transcriber {

    override suspend fun transcribe(wav: ByteArray, config: VoiceInputConfig): String {
        val provider = config.model.provider
        try {
            return when (provider) {
                Provider.OPENAI -> openAI.transcribe("Bearer ${config.apiKey}", form(wav, config)).text
                Provider.GROQ -> groq.transcribe("Bearer ${config.apiKey}", form(wav, config)).text
                Provider.GOOGLE -> google.transcribeWithGemini(config.apiKey, googleRequest(wav, config)).text()
            }.orEmpty().trim()
        } catch (e: CancellationException) {
            throw e
        } catch (e: HttpException) {
            throw TranscriptionErrors.forStatus(provider, e.code())
        } catch (e: Exception) {
            throw TranscriptionErrors.forFailure(provider, e)
        }
    }

    // The audio goes straight from memory, so no copy of it is left on the phone.
    private fun form(wav: ByteArray, config: VoiceInputConfig): RequestBody {
        val form = MultipartBody.Builder().setType(MultipartBody.FORM)
        TranscriptionFields.forConfig(config).forEach { (name, value) -> form.addFormDataPart(name, value) }
        form.addFormDataPart("file", "recording.wav", wav.toRequestBody("audio/wav".toMediaType()))
        return form.build()
    }

    private fun googleRequest(wav: ByteArray, config: VoiceInputConfig): GeminiSpeechRequest {
        val language = Languages.forGoogle(config.languages, Locale.getDefault().language)
        return GeminiSpeechRequest(
            config = GeminiRecognitionConfig(
                languageCode = language.googleCode,
                // Google has no "latest_long" for Mandarin.
                model = if (language.code == "zh") "default" else "latest_long"
            ),
            audio = GeminiAudioContent(Base64.encodeToString(wav, Base64.NO_WRAP))
        )
    }
}
