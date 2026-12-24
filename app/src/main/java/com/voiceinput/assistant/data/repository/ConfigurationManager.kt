package com.voiceinput.assistant.data.repository

import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig

class ConfigurationManager(
    private val prefs: KeyValueStore,
    private val apiKeys: ApiKeyStore
) {

    companion object {
        private const val KEY_MODEL = "selected_model"
        private const val KEY_LANGUAGES = "selected_language"
        private const val KEY_TEMPERATURE = "temperature"
        private const val KEY_AUTO_START_RECORDING = "auto_start_recording"
        private const val KEY_TRANSCRIPTION_DELAY = "transcription_delay"
        private const val KEY_APP_THEME = "app_theme"
        private const val KEY_FLOATING_BUTTON_ENABLED = "floating_button_enabled"

        // Version 1.1 and older kept the API key here, readable, in two places.
        private const val OLD_KEY_CONFIG = "current_config"
        private const val OLD_KEY_API_KEY = "api_key"
    }

    enum class AppTheme {
        DARK_BLUE,
        AMOLED_BLACK, // Pure black for AMOLED
        DARK_GRAY
    }

    init {
        moveOldApiKey()
    }

    /** Encrypts a key saved by an older version, and removes the readable copies. */
    private fun moveOldApiKey() {
        val oldKey = prefs.string(OLD_KEY_API_KEY) ?: return
        val provider = getSelectedModel().provider
        try {
            if (apiKeys.get(provider).isEmpty()) apiKeys.set(provider, oldKey)
        } catch (e: Exception) {
            return // Encryption isn't available right now. Try again at the next start.
        }
        if (apiKeys.get(provider).isNotEmpty() || ApiKeyStore.clean(oldKey).isEmpty()) {
            prefs.put(OLD_KEY_CONFIG to null, OLD_KEY_API_KEY to null)
        }
    }

    /** Throws if an API key can't be encrypted. */
    fun saveConfiguration(
        model: AIModel,
        languages: List<String>,
        temperature: Float,
        changedApiKeys: Map<Provider, String>
    ) {
        changedApiKeys.forEach { (provider, apiKey) -> apiKeys.set(provider, apiKey) }
        prefs.put(
            KEY_MODEL to model.id,
            KEY_LANGUAGES to Languages.format(languages),
            KEY_TEMPERATURE to temperature
        )
    }

    fun getCurrentConfig(): VoiceInputConfig {
        val model = getSelectedModel()
        return VoiceInputConfig(
            apiKey = getApiKey(model.provider),
            model = model,
            languages = getSelectedLanguages(),
            temperature = getTemperature()
        )
    }

    fun getApiKey(provider: Provider): String = apiKeys.get(provider)

    fun getSelectedModel(): AIModel {
        val modelId = prefs.string(KEY_MODEL)
        return AIModel.values().find { it.id == modelId } ?: AIModel.GROQ_WHISPER_LARGE_V3_TURBO
    }

    fun getSelectedLanguages(): List<String> = Languages.parse(prefs.string(KEY_LANGUAGES))

    fun getTemperature(): Float = prefs.float(KEY_TEMPERATURE, 0.3f)

    fun getAutoStartRecording(): Boolean = prefs.boolean(KEY_AUTO_START_RECORDING, false)

    fun setAutoStartRecording(autoStart: Boolean) = prefs.put(KEY_AUTO_START_RECORDING to autoStart)

    fun getTranscriptionDelay(): Int = prefs.int(KEY_TRANSCRIPTION_DELAY, 2000) // Default 2 seconds

    fun setTranscriptionDelay(delayMs: Int) = prefs.put(KEY_TRANSCRIPTION_DELAY to delayMs)

    fun getAppTheme(): AppTheme =
        AppTheme.values().find { it.name == prefs.string(KEY_APP_THEME) } ?: AppTheme.DARK_GRAY

    fun setAppTheme(theme: AppTheme) = prefs.put(KEY_APP_THEME to theme.name)

    fun getFloatingButtonEnabled(): Boolean = prefs.boolean(KEY_FLOATING_BUTTON_ENABLED, false)

    fun setFloatingButtonEnabled(enabled: Boolean) = prefs.put(KEY_FLOATING_BUTTON_ENABLED to enabled)

    fun isConfigured(): Boolean = getCurrentConfig().apiKey.isNotEmpty()
}
