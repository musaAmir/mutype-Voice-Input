package com.voiceinput.assistant

import android.app.Application
import android.content.Intent
import android.provider.Settings
import com.google.gson.Gson
import com.voiceinput.assistant.data.audio.AudioRecorder
import com.voiceinput.assistant.data.network.OpenAIApiService
import com.voiceinput.assistant.data.network.GroqApiService
import com.voiceinput.assistant.data.network.GeminiApiService
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.data.repository.VoiceInputRepository
import com.voiceinput.assistant.services.FloatingVoiceService
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
class VoiceInputApplication : Application() {
    
    private lateinit var configManager: ConfigurationManager
    private lateinit var repository: VoiceInputRepository
    
    override fun onCreate() {
        super.onCreate()
        instance = this
        
        // Initialize dependencies manually
        val gson = Gson()
        configManager = ConfigurationManager(this, gson)
        
        // Create API services
        val retrofit = Retrofit.Builder()
            .baseUrl("https://api.openai.com/")
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
        val openAIApiService = retrofit.create(OpenAIApiService::class.java)
        
        val groqRetrofit = Retrofit.Builder()
            .baseUrl("https://api.groq.com/")
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
        val groqApiService = groqRetrofit.create(GroqApiService::class.java)
        
        val geminiRetrofit = Retrofit.Builder()
            .baseUrl("https://speech.googleapis.com/")
            .addConverterFactory(GsonConverterFactory.create(gson))
            .build()
        val geminiApiService = geminiRetrofit.create(GeminiApiService::class.java)
        
        val audioRecorder = AudioRecorder(this)
        
        repository = VoiceInputRepository(
            openAIApiService,
            groqApiService, 
            geminiApiService,
            audioRecorder,
            configManager
        )
        
        // Auto-start floating service if it was previously enabled and we have permission
        try {
            // Add a small delay to ensure all dependencies are initialized
            android.os.Handler(android.os.Looper.getMainLooper()).postDelayed({
                try {
                    if (configManager.getFloatingButtonEnabled() && 
                        Settings.canDrawOverlays(this)) {
                        val serviceIntent = Intent(this, FloatingVoiceService::class.java)
                        startService(serviceIntent)
                    }
                } catch (e: Exception) {
                    // Ignore errors during auto-start - user can manually enable in settings
                }
            }, 1000) // 1 second delay
        } catch (e: Exception) {
            // Ignore errors during auto-start - user can manually enable in settings
        }
    }
    
    fun getConfigManager(): ConfigurationManager = configManager
    fun getRepository(): VoiceInputRepository = repository
    
    companion object {
        lateinit var instance: VoiceInputApplication
            private set
    }
}