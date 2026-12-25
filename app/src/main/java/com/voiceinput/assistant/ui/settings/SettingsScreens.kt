package com.voiceinput.assistant.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.input.KeyboardCapitalization
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.voiceinput.assistant.AppContainer
import com.voiceinput.assistant.BuildConfig
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.model.Vocabulary
import com.voiceinput.assistant.data.repository.AppColor
import com.voiceinput.assistant.data.repository.AppTheme
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.data.repository.Settings
import com.voiceinput.assistant.services.KeyboardButton
import com.voiceinput.assistant.services.VoiceKeyboard
import com.voiceinput.assistant.ui.Routes
import com.voiceinput.assistant.ui.components.LanguageList
import com.voiceinput.assistant.ui.components.LinkRow
import com.voiceinput.assistant.ui.components.Mark
import com.voiceinput.assistant.ui.components.Note
import com.voiceinput.assistant.ui.components.RadioRow
import com.voiceinput.assistant.ui.components.Screen
import com.voiceinput.assistant.ui.components.ScrollingScreen
import com.voiceinput.assistant.ui.components.SwitchRow
import com.voiceinput.assistant.ui.components.describeModel
import com.voiceinput.assistant.ui.components.openWeb

@Composable
fun SettingsScreen(config: ConfigurationManager, settings: Settings, onOpen: (String) -> Unit, onBack: () -> Unit) =
    ScrollingScreen("Settings", onBack) {
        val context = LocalContext.current
        var voiceKeyboard by remember { mutableStateOf(VoiceKeyboard.isOn(context)) }
        var keyboardButton by remember { mutableStateOf(KeyboardButton.isOn(context)) }
        LifecycleResumeEffect(Unit) {
            voiceKeyboard = VoiceKeyboard.isOn(context)
            keyboardButton = KeyboardButton.isOn(context)
            onPauseOrDispose {}
        }

        LinkRow("Provider", settings.describeModel()) { onOpen(Routes.PROVIDER) }
        LinkRow("Languages", Languages.describe(settings.languages)) { onOpen(Routes.LANGUAGES) }
        LinkRow(
            "Vocabulary",
            when (val count = settings.vocabulary.size) {
                0 -> "Names and words that are often misspelled"
                1 -> "One word"
                else -> "$count words"
            }
        ) { onOpen(Routes.VOCABULARY) }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        LinkRow("Appearance", "${settings.theme.displayName}, ${settings.color.displayName.lowercase()}") { onOpen(Routes.APPEARANCE) }
        LinkRow("Voice keyboard", if (voiceKeyboard) "On" else "Off. It works in every app.") {
            onOpen(Routes.VOICE_KEYBOARD)
        }
        if (KeyboardButton.AVAILABLE) {
            LinkRow("Button at the keyboard", if (keyboardButton) "On" else "Off. It works with every keyboard.") {
                onOpen(Routes.KEYBOARD_BUTTON)
            }
        }
        SwitchRow(
            "Save history",
            if (settings.keepHistory) "Texts stay on this phone. Audio is never saved."
            else "New texts aren't saved. Earlier ones stay until you delete them.",
            settings.keepHistory, config::setKeepHistory
        )
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        LinkRow("Show the guide", "Set up mutype step by step") { onOpen(Routes.GUIDE) }
        LinkRow("About and privacy", "Version ${BuildConfig.VERSION_NAME}") { onOpen(Routes.ABOUT) }
    }

@Composable
fun ProviderScreen(container: AppContainer, settings: Settings, onBack: () -> Unit) =
    ScrollingScreen("Provider", onBack) {
        Note("Your voice goes straight from this phone to the provider you choose, with your own key.")
        ProviderPicker(container, settings)
    }

@Composable
fun LanguagesScreen(config: ConfigurationManager, settings: Settings, onBack: () -> Unit) =
    Screen("Languages", onBack) { padding ->
        LanguageList(settings.languages, settings.model.provider, config::setLanguages, Modifier.fillMaxSize(), padding)
    }

@Composable
fun VocabularyScreen(config: ConfigurationManager, settings: Settings, onBack: () -> Unit) =
    ScrollingScreen("Vocabulary", onBack) {
        // What is typed is kept as it is, while what is saved is tidied up.
        var text by rememberSaveable { mutableStateOf(Vocabulary.format(settings.vocabulary)) }
        Column {
            Note("Names and words that are often misspelled, one on each line. They are sent along with every dictation.")
            OutlinedTextField(
                text, { text = it; config.setVocabulary(Vocabulary.parse(it)) },
                Modifier.fillMaxWidth().padding(horizontal = 20.dp, vertical = 8.dp),
                label = { Text("Words") }, minLines = 8, shape = RoundedCornerShape(20.dp),
                supportingText = { Text("${settings.vocabulary.size} of ${Vocabulary.MAX_WORDS}") },
                keyboardOptions = KeyboardOptions(capitalization = KeyboardCapitalization.None, autoCorrectEnabled = false)
            )
            settings.model.provider.vocabularyNote?.let { Note(it) }
        }
    }

@Composable
fun AppearanceScreen(config: ConfigurationManager, settings: Settings, onBack: () -> Unit) =
    ScrollingScreen("Appearance", onBack) {
        Column(Modifier.selectableGroup()) {
            for (theme in AppTheme.entries) {
                RadioRow(
                    theme.displayName,
                    if (theme == AppTheme.BLACK) "Saves battery on OLED screens" else null,
                    settings.theme == theme
                ) { config.setTheme(theme) }
            }
        }
        HorizontalDivider(Modifier.padding(vertical = 8.dp))
        Column(Modifier.selectableGroup()) {
            for (color in AppColor.entries) {
                if (color == AppColor.PHONE && Build.VERSION.SDK_INT < Build.VERSION_CODES.S) continue
                RadioRow(
                    color.displayName,
                    if (color == AppColor.PHONE) "Follow your wallpaper" else null,
                    settings.color == color
                ) { config.setColor(color) }
            }
        }
    }

@Composable
fun AboutScreen(onBack: () -> Unit) = ScrollingScreen("About and privacy", onBack) {
    val context = LocalContext.current
    Mark(56.dp, Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
    Text("mutype ${BuildConfig.VERSION_NAME}", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.headlineSmall)
    Note("mutype has no server, no account and no tracking.")
    Note("The microphone is on only while the panel says Listening. The recording is kept in memory, sent to the provider you chose, and then forgotten. The provider's own terms say what happens to it there.")
    Note("The voice keyboard is off until you turn it on. It only sees the characters around the cursor, and never saves or sends them.")
    if (KeyboardButton.AVAILABLE) {
        Note("The button at the keyboard is off until you turn it on. What it sees on the screen is never saved or sent.")
    }
    Note("Your keys are encrypted on this phone. Keys and history are left out of backups.")
    LinkRow("Source code", "github.com/musaAmir/mutype-Voice-Input") {
        context.openWeb("https://github.com/musaAmir/mutype-Voice-Input")
    }
}
