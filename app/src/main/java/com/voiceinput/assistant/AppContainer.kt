package com.voiceinput.assistant

import android.content.Context
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.google.gson.Gson
import com.voiceinput.assistant.data.audio.DeviceMicrophone
import com.voiceinput.assistant.data.network.ApiTranscriber
import com.voiceinput.assistant.data.network.GeminiApiService
import com.voiceinput.assistant.data.network.GroqApiService
import com.voiceinput.assistant.data.network.OpenAIApiService
import com.voiceinput.assistant.data.repository.ApiKeyStore
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.data.repository.DeviceKey
import com.voiceinput.assistant.data.repository.PreferencesStore
import com.voiceinput.assistant.data.repository.SecretBox
import com.voiceinput.assistant.data.repository.VoiceInputRepository
import com.voiceinput.assistant.viewmodels.MainViewModel
import com.voiceinput.assistant.viewmodels.SettingsViewModel
import okhttp3.OkHttpClient
import retrofit2.Retrofit
import retrofit2.converter.gson.GsonConverterFactory
import java.util.concurrent.TimeUnit

/** Makes the parts that live as long as the app, and hands them to the screens. */
class AppContainer(private val context: Context) {

    private fun store(name: String) =
        PreferencesStore(context.getSharedPreferences(name, Context.MODE_PRIVATE))

    // "api_keys" is left out of backups, see res/xml/backup_rules.xml.
    val settings = ConfigurationManager(
        prefs = store("voice_input_config"),
        apiKeys = ApiKeyStore(store("api_keys"), SecretBox(DeviceKey::get))
    )

    // The default of 10 seconds is too short for longer recordings.
    private val client = OkHttpClient.Builder()
        .connectTimeout(15, TimeUnit.SECONDS)
        .writeTimeout(60, TimeUnit.SECONDS)
        .readTimeout(60, TimeUnit.SECONDS)
        .build()

    private inline fun <reified T> api(url: String): T = Retrofit.Builder()
        .baseUrl(url)
        .client(client)
        .addConverterFactory(GsonConverterFactory.create(Gson()))
        .build()
        .create(T::class.java)

    val dictations = VoiceInputRepository(
        DeviceMicrophone(context),
        ApiTranscriber(
            api<OpenAIApiService>("https://api.openai.com/"),
            api<GroqApiService>("https://api.groq.com/"),
            api<GeminiApiService>("https://speech.googleapis.com/")
        ),
        settings::getCurrentConfig
    )

    val mainViewModel = viewModelFactory { initializer { MainViewModel(dictations, settings) } }
    val settingsViewModel = viewModelFactory { initializer { SettingsViewModel(settings, dictations) } }
}
