package com.voiceinput.assistant.viewmodels

import androidx.lifecycle.ViewModel
import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig
import com.voiceinput.assistant.data.network.TranscriptionException
import com.voiceinput.assistant.data.repository.ApiKeyStore
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.data.repository.VoiceInputRepository
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import javax.inject.Inject

/** Holds what is chosen on the settings screen. Nothing takes effect until [saveSettings]. */
@HiltViewModel
class SettingsViewModel @Inject constructor(
    private val configManager: ConfigurationManager,
    private val repository: VoiceInputRepository
) : ViewModel() {

    // In the order they appear in the UI
    private val availableModels = listOf(
        AIModel.GROQ_WHISPER_LARGE_V3_TURBO,
        AIModel.GROQ_WHISPER_LARGE_V3,
        AIModel.GPT_TRANSCRIBE,
        AIModel.GPT_4O_MINI_TRANSCRIBE,
        AIModel.GPT_4O_TRANSCRIBE,
        AIModel.WHISPER_1,
        AIModel.GEMINI_SPEECH
    )

    /** Keys typed on this screen but not saved yet. */
    private val changedApiKeys = mutableMapOf<Provider, String>()

    private val _uiState = MutableStateFlow(
        configManager.getCurrentConfig().let {
            SettingsUiState(
                model = it.model,
                apiKey = it.apiKey,
                languages = it.languages,
                temperature = it.temperature
            )
        }
    )
    val uiState: StateFlow<SettingsUiState> = _uiState.asStateFlow()

    private val _events = MutableSharedFlow<Event>()
    val events: SharedFlow<Event> = _events.asSharedFlow()

    fun getModelDisplayNames(): List<String> =
        availableModels.map { "${it.displayName} (${it.provider.displayName})" }

    fun indexOf(model: AIModel): Int = availableModels.indexOf(model)

    /** Also switches to the key of the model's provider. */
    fun onModelSelected(index: Int) {
        val model = availableModels.getOrNull(index) ?: return
        _uiState.update { it.copy(model = model, apiKey = apiKeyFor(model.provider)) }
    }

    fun onLanguagesSelected(codes: List<String>) {
        _uiState.update { it.copy(languages = Languages.parse(Languages.format(codes))) }
    }

    fun onTemperatureChanged(temperature: Float) {
        _uiState.update { it.copy(temperature = temperature) }
    }

    fun updateApiKey(apiKey: String) {
        val provider = _uiState.value.model.provider
        if (apiKey == apiKeyFor(provider)) return
        changedApiKeys[provider] = apiKey
        _uiState.update { it.copy(apiKey = apiKey) }
    }

    private fun apiKeyFor(provider: Provider): String =
        changedApiKeys[provider] ?: configManager.getApiKey(provider)

    suspend fun saveSettings() {
        val state = _uiState.value
        try {
            configManager.saveConfiguration(
                model = state.model,
                languages = state.languages,
                temperature = state.temperature,
                changedApiKeys = changedApiKeys
            )
        } catch (e: Exception) {
            _events.emit(Event.Failed("The phone couldn't encrypt the API key, so nothing was saved."))
            return
        }
        changedApiKeys.clear()
        _events.emit(Event.SettingsSaved)
    }

    suspend fun testConnection() {
        val state = _uiState.value
        val config = VoiceInputConfig(
            apiKey = ApiKeyStore.clean(state.apiKey),
            model = state.model,
            languages = state.languages,
            temperature = state.temperature
        )
        try {
            repository.testConnection(config)
            _events.emit(Event.TestConnectionSuccess)
        } catch (e: TranscriptionException) {
            _events.emit(Event.Failed(e.message))
        }
    }

    sealed class Event {
        object SettingsSaved : Event()
        object TestConnectionSuccess : Event()
        data class Failed(val message: String) : Event()
    }
}

data class SettingsUiState(
    val model: AIModel,
    val apiKey: String,
    val languages: List<String>,
    val temperature: Float
) {
    val canTestConnection: Boolean
        get() = apiKey.isNotBlank()
}
