package com.voiceinput.assistant.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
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
import com.voiceinput.assistant.data.repository.AppTheme
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.data.repository.Settings
import com.voiceinput.assistant.services.FloatingButton
import com.voiceinput.assistant.ui.Routes
import com.voiceinput.assistant.ui.components.LanguageList
import com.voiceinput.assistant.ui.components.LinkRow
import com.voiceinput.assistant.ui.components.Mark
import com.voiceinput.assistant.ui.components.Note
import com.voiceinput.assistant.ui.components.RadioRow
import com.voiceinput.assistant.ui.components.Screen
import com.voiceinput.assistant.ui.components.ScrollingScreen
import com.voiceinput.assistant.ui.components.SwitchRow
import com.voiceinput.assistant.ui.components.open
import com.voiceinput.assistant.ui.components.openWeb

@Composable
fun SettingsScreen(config: ConfigurationManager, settings: Settings, onOpen: (String) -> Unit, onBack: () -> Unit) =
    ScrollingScreen("Settings", onBack) {
        val context = LocalContext.current
        var canShowButton by remember { mutableStateOf(FloatingButton.canShow(context)) }
        // Set while the user is in Android's settings to allow the button.
        var waitingForPermission by rememberSaveable { mutableStateOf(false) }
        LifecycleResumeEffect(Unit) {
            canShowButton = FloatingButton.canShow(context)
            if (waitingForPermission && canShowButton) FloatingButton.setEnabled(context, config, true)
            waitingForPermission = false
            onPauseOrDispose {}
        }

        LinkRow("Provider", "${settings.model.provider.displayName}, ${settings.model.displayName}") { onOpen(Routes.PROVIDER) }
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
        LinkRow("Appearance", settings.theme.displayName) { onOpen(Routes.APPEARANCE) }
        SwitchRow(
            "Floating button", "Dictate from any app. The text is copied.",
            settings.floatingButton && canShowButton
        ) { on ->
            if (on && !canShowButton) {
                waitingForPermission = true
                context.open(FloatingButton.permissionScreen(context))
            } else {
                FloatingButton.setEnabled(context, config, on)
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
        Column(Modifier.imePadding()) {
            Note("Your voice goes straight from this phone to the provider you choose, with your own key.")
            ProviderPicker(container, settings)
        }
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
        Column(Modifier.imePadding()) {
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
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.S) {
            HorizontalDivider(Modifier.padding(vertical = 8.dp))
            SwitchRow("Use the phone's colors", "Follows your wallpaper", settings.phoneColors, config::setPhoneColors)
        }
    }

@Composable
fun AboutScreen(onBack: () -> Unit) = ScrollingScreen("About and privacy", onBack) {
    val context = LocalContext.current
    Mark(56.dp, Modifier.padding(horizontal = 20.dp, vertical = 12.dp))
    Text("mutype ${BuildConfig.VERSION_NAME}", Modifier.padding(horizontal = 20.dp), style = MaterialTheme.typography.headlineSmall)
    Note("mutype has no server, no account and no tracking.")
    Note("The microphone is on only while the panel says Listening. The recording is kept in memory, sent to the provider you chose, and then forgotten. The provider's own terms say what happens to it there.")
    Note("Your keys are encrypted on this phone. Keys and history are left out of backups.")
    LinkRow("Source code", "github.com/musaAmir/mutype-Voice-Input") {
        context.openWeb("https://github.com/musaAmir/mutype-Voice-Input")
    }
}
