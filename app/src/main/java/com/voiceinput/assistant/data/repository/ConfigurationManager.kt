package com.voiceinput.assistant.data.repository

import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.model.VoiceInputConfig
import com.voiceinput.assistant.data.model.Vocabulary
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

enum class AppTheme(val displayName: String) {
    SYSTEM("Same as the phone"),
    LIGHT("Light"),
    DARK("Dark"),
    BLACK("Black")
}

enum class AppColor(val displayName: String) {
    MINT("Mint"),
    ORANGE("Orange"),
    /** Made by Android 12 and later from the wallpaper. */
    PHONE("The phone's colors")
}

/** Everything the user has chosen, except the keys themselves. */
data class Settings(
    val model: AIModel,
    val languages: List<String>,
    val vocabulary: List<String>,
    val customUrl: String,
    val customModel: String,
    val theme: AppTheme,
    val color: AppColor,
    /** Whether the floating button of version 2.0 and older was on. The button at the keyboard took its place. */
    val floatingButton: Boolean,
    val keepHistory: Boolean,
    val guideDone: Boolean,
    /** Providers that have a key. */
    val withKey: Set<Provider>
) {
    /** Whether [provider] could be used right now. */
    fun isReady(provider: Provider): Boolean = VoiceInputConfig(
        apiKey = if (provider in withKey) "saved" else "",
        model = provider.models.first(),
        customUrl = customUrl
    ).problem == null

    val isReady: Boolean get() = isReady(model.provider)
}

/** Reads and saves settings. Every change is saved at once and shows in [settings]. */
class ConfigurationManager(
    private val prefs: KeyValueStore,
    private val apiKeys: ApiKeyStore
) {

    // The names are what versions 1.1 and older used, so that their settings are still found.
    private companion object {
        const val MODEL = "selected_model"
        const val LANGUAGES = "selected_language"
        const val THEME = "app_theme"
        const val FLOATING_BUTTON = "floating_button_enabled"
        const val VOCABULARY = "vocabulary"
        const val CUSTOM_URL = "custom_url"
        const val CUSTOM_MODEL = "custom_model"
        const val COLOR = "app_color"
        const val KEEP_HISTORY = "keep_history"
        const val GUIDE_DONE = "guide_done"

        /** On or off, in version 2.0 to 2.2. */
        const val PHONE_COLORS = "phone_colors"

        // Version 1.1 and older kept the API key here, readable, in two places.
        const val OLD_CONFIG = "current_config"
        const val OLD_API_KEY = "api_key"
    }

    init {
        moveOldApiKey()
    }

    private val _settings = MutableStateFlow(read())
    val settings: StateFlow<Settings> = _settings.asStateFlow()

    /** Encrypts a key saved by an older version, and removes the readable copies. */
    private fun moveOldApiKey() {
        val oldKey = prefs.string(OLD_API_KEY) ?: return
        val provider = AIModel.fromId(prefs.string(MODEL)).provider
        try {
            if (apiKeys.get(provider).isEmpty()) apiKeys.set(provider, oldKey)
        } catch (e: Exception) {
            return // Encryption isn't available right now. Try again at the next start.
        }
        if (apiKeys.get(provider).isNotEmpty() || ApiKeyStore.clean(oldKey).isEmpty()) {
            prefs.put(OLD_CONFIG to null, OLD_API_KEY to null)
        }
    }

    private fun read(): Settings {
        val withKey = Provider.entries.filter { apiKeys.get(it).isNotEmpty() }.toSet()
        return Settings(
            model = AIModel.fromId(prefs.string(MODEL)),
            languages = Languages.parse(prefs.string(LANGUAGES)),
            vocabulary = Vocabulary.parse(prefs.string(VOCABULARY).orEmpty()),
            customUrl = prefs.string(CUSTOM_URL).orEmpty(),
            customModel = prefs.string(CUSTOM_MODEL).orEmpty(),
            theme = when (val saved = prefs.string(THEME)) {
                "AMOLED_BLACK" -> AppTheme.BLACK
                "DARK_BLUE", "DARK_GRAY" -> AppTheme.DARK
                else -> AppTheme.entries.find { it.name == saved } ?: AppTheme.DARK
            },
            color = AppColor.entries.find { it.name == prefs.string(COLOR) }
                ?: if (prefs.boolean(PHONE_COLORS, false)) AppColor.PHONE else AppColor.MINT,
            floatingButton = prefs.boolean(FLOATING_BUTTON, false),
            keepHistory = prefs.boolean(KEEP_HISTORY, true),
            // Whoever already has a key knows how the app works.
            guideDone = prefs.boolean(GUIDE_DONE, withKey.isNotEmpty()),
            withKey = withKey
        )
    }

    private fun save(vararg changes: Pair<String, Any?>) {
        prefs.put(*changes)
        _settings.value = read()
    }

    fun setModel(model: AIModel) = save(MODEL to model.id)
    fun setLanguages(codes: List<String>) = save(LANGUAGES to Languages.format(codes))
    fun setVocabulary(words: List<String>) = save(VOCABULARY to Vocabulary.format(words))
    fun setCustomServer(url: String, model: String) = save(CUSTOM_URL to url.trim(), CUSTOM_MODEL to model.trim())
    fun setTheme(theme: AppTheme) = save(THEME to theme.name)
    fun setColor(color: AppColor) = save(COLOR to color.name)
    fun forgetFloatingButton() = save(FLOATING_BUTTON to null)
    fun setKeepHistory(on: Boolean) = save(KEEP_HISTORY to on)
    fun setGuideDone() = save(GUIDE_DONE to true)

    fun getApiKey(provider: Provider): String = apiKeys.get(provider)

    /** An empty key removes the saved one. Throws if the key can't be encrypted. */
    fun setApiKey(provider: Provider, apiKey: String) {
        apiKeys.set(provider, apiKey)
        // Otherwise removing the key would bring the guide back.
        save(GUIDE_DONE to _settings.value.guideDone)
    }

    /** What a dictation uses. */
    fun config(model: AIModel = settings.value.model): VoiceInputConfig = settings.value.let {
        VoiceInputConfig(
            apiKey = getApiKey(model.provider),
            model = model,
            languages = it.languages,
            vocabulary = it.vocabulary,
            customUrl = it.customUrl,
            customModel = it.customModel
        )
    }
}
