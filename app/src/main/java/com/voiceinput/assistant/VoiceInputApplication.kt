package com.voiceinput.assistant

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.google.gson.Gson
import com.voiceinput.assistant.data.network.OpenAIApiService
import com.voiceinput.assistant.data.network.GroqApiService
import com.voiceinput.assistant.data.network.GeminiApiService
import com.voiceinput.assistant.data.audio.DeviceMicrophone
import com.voiceinput.assistant.data.network.ApiTranscriber
import com.voiceinput.assistant.data.repository.ApiKeyStore
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.data.repository.DeviceKey
import com.voiceinput.assistant.data.repository.PreferencesStore
import com.voiceinput.assistant.data.repository.SecretBox
import com.voiceinput.assistant.data.repository.VoiceInputRepository
import com.voiceinput.assistant.services.FloatingButton
import dagger.Module
import dagger.Provides
import dagger.hilt.InstallIn
import dagger.hilt.android.HiltAndroidApp
import dagger.hilt.android.qualifiers.ApplicationContext
import dagger.hilt.components.SingletonComponent
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit
import javax.inject.Inject
import javax.inject.Named
import javax.inject.Singleton

@HiltAndroidApp
class VoiceInputApplication : Application() {
    
    @Inject
    lateinit var configManager: ConfigurationManager
    
    override fun onCreate() {
        super.onCreate()
        deleteOldRecordings()

        // Show the floating button again if it was on. A small delay lets the app finish starting.
        Handler(Looper.getMainLooper()).postDelayed({ FloatingButton.restore(this, configManager) }, 1000)
    }

    /** Version 1.1 and older left the recording behind when a transcription failed. */
    private fun deleteOldRecordings() {
        val old = cacheDir.listFiles { file -> file.name.startsWith("audio_") && file.name.endsWith(".wav") }
        old?.forEach { it.delete() }
    }
}

@Module
@InstallIn(SingletonComponent::class)
object AppModule {

    @Provides
    @Singleton
    fun provideGson(): Gson {
        return Gson()
    }

    @Provides
    @Singleton
    fun provideHttpClient(): OkHttpClient {
        // The default of 10 seconds is too short for longer recordings.
        return OkHttpClient.Builder()
            .connectTimeout(15, TimeUnit.SECONDS)
            .writeTimeout(60, TimeUnit.SECONDS)
            .readTimeout(60, TimeUnit.SECONDS)
            .build()
    }

    @Provides
    @Singleton
    fun provideConfigurationManager(@ApplicationContext context: Context): ConfigurationManager {
        fun store(name: String) =
            PreferencesStore(context.getSharedPreferences(name, Context.MODE_PRIVATE))

        // "api_keys" is left out of backups, see res/xml/backup_rules.xml.
        return ConfigurationManager(
            prefs = store("voice_input_config"),
            apiKeys = ApiKeyStore(store("api_keys"), SecretBox(DeviceKey::get))
        )
    }

    @Provides
    @Singleton
    fun provideVoiceInputRepository(
        microphone: DeviceMicrophone,
        transcriber: ApiTranscriber,
        configManager: ConfigurationManager
    ): VoiceInputRepository {
        return VoiceInputRepository(microphone, transcriber, configManager::getCurrentConfig)
    }

    @Provides
    @Singleton
    fun provideRetrofit(gson: Gson, client: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://api.openai.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideOpenAIApiService(retrofit: Retrofit): OpenAIApiService {
        return retrofit.create(OpenAIApiService::class.java)
    }

    @Provides
    @Singleton
    @Named("groq")
    fun provideGroqRetrofit(gson: Gson, client: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://api.groq.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideGroqApiService(@Named("groq") retrofit: Retrofit): GroqApiService {
        return retrofit.create(GroqApiService::class.java)
    }

    @Provides
    @Singleton
    @Named("gemini")
    fun provideGeminiRetrofit(gson: Gson, client: OkHttpClient): Retrofit {
        return Retrofit.Builder()
            .baseUrl("https://speech.googleapis.com/")
            .client(client)
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
    }

    @Provides
    @Singleton
    fun provideGeminiApiService(@Named("gemini") retrofit: Retrofit): GeminiApiService {
        return retrofit.create(GeminiApiService::class.java)
    }
}

