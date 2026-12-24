package com.voiceinput.assistant

import android.content.Context
import com.voiceinput.assistant.data.audio.DeviceMicrophone
import com.voiceinput.assistant.data.history.HistoryStore
import com.voiceinput.assistant.data.network.ApiTranscriber
import com.voiceinput.assistant.data.repository.ApiKeyStore
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.data.repository.DeviceKey
import com.voiceinput.assistant.data.repository.PreferencesStore
import com.voiceinput.assistant.data.repository.SecretBox
import com.voiceinput.assistant.data.repository.VoiceInputRepository
import java.io.File
import java.util.concurrent.Executors

/** Makes the parts that live as long as the app, and hands them to the screens. */
class AppContainer(private val context: Context) {

    private fun store(name: String) =
        PreferencesStore(context.getSharedPreferences(name, Context.MODE_PRIVATE))

    // "api_keys" is left out of backups, see res/xml/backup_rules.xml.
    val configuration = ConfigurationManager(
        prefs = store("voice_input_config"),
        apiKeys = ApiKeyStore(store("api_keys"), SecretBox(DeviceKey::get))
    )

    // Android never backs up this folder.
    val history = HistoryStore(File(context.noBackupFilesDir, "history.json"), Executors.newSingleThreadExecutor())

    val dictations = VoiceInputRepository(
        DeviceMicrophone(context),
        ApiTranscriber(),
        { configuration.config() }
    ) { text, config ->
        if (configuration.settings.value.keepHistory) history.add(text, config.model.provider.displayName)
    }
}
