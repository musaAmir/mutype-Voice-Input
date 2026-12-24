package com.voiceinput.assistant.ui.home

import android.Manifest
import android.content.Intent
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.voiceinput.assistant.R
import com.voiceinput.assistant.data.history.HistoryEntry
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.repository.Settings
import com.voiceinput.assistant.services.KeyboardButton
import com.voiceinput.assistant.services.VoiceKeyboard
import com.voiceinput.assistant.ui.components.describeModel
import com.voiceinput.assistant.ui.Routes
import com.voiceinput.assistant.ui.VoiceApp
import com.voiceinput.assistant.ui.VoiceRecognitionActivityModern
import com.voiceinput.assistant.ui.appPage
import com.voiceinput.assistant.ui.components.AppIcon
import com.voiceinput.assistant.ui.components.IconAction
import com.voiceinput.assistant.ui.components.LinkRow
import com.voiceinput.assistant.ui.components.Mark
import com.voiceinput.assistant.ui.components.Note
import com.voiceinput.assistant.ui.components.open
import com.voiceinput.assistant.ui.hasMicrophone
import com.voiceinput.assistant.ui.history.HistoryRow

@Composable
fun HomeScreen(settings: Settings, history: List<HistoryEntry>, onOpen: (String) -> Unit) {
    val context = LocalContext.current
    var voiceApp by remember { mutableStateOf(VoiceApp.current(context)) }
    var microphone by remember { mutableStateOf(context.hasMicrophone()) }
    var voiceKeyboard by remember { mutableStateOf(VoiceKeyboard.isOn(context)) }
    var keyboardButton by remember { mutableStateOf(KeyboardButton.isOn(context)) }
    // All of them can change in Android's settings while the app is open.
    LifecycleResumeEffect(Unit) {
        voiceApp = VoiceApp.current(context)
        microphone = context.hasMicrophone()
        voiceKeyboard = VoiceKeyboard.isOn(context)
        keyboardButton = KeyboardButton.isOn(context)
        onPauseOrDispose {}
    }

    Scaffold { padding ->
        Column(
            Modifier.verticalScroll(rememberScrollState()).padding(padding).padding(bottom = 24.dp).fillMaxWidth(),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Column(Modifier.widthIn(max = 640.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(20.dp)) {
                Row(
                    Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp, top = 12.dp),
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Mark(28.dp)
                    Text(
                        "mutype", Modifier.weight(1f).semantics { heading() },
                        style = MaterialTheme.typography.headlineSmall
                    )
                    IconAction(R.drawable.ic_settings, "Settings") { onOpen(Routes.SETTINGS) }
                }

                // One way in is enough: the microphone on the keyboard, the voice keyboard or the button.
                val wayIn = voiceApp is VoiceApp.Mutype || voiceKeyboard || keyboardButton
                val hadFloatingButton = settings.floatingButton && !voiceKeyboard && !keyboardButton
                if (!settings.isReady || !microphone || !wayIn || hadFloatingButton) {
                    MissingSteps(settings, microphone, voiceApp.takeUnless { wayIn }, hadFloatingButton, onOpen)
                }

                DictateButton(enabled = settings.isReady) {
                    context.startActivity(Intent(context, VoiceRecognitionActivityModern::class.java))
                }

                Column {
                    LinkRow("Languages", Languages.describe(settings.languages)) { onOpen(Routes.LANGUAGES) }
                    LinkRow("Provider", settings.describeModel()) {
                        onOpen(Routes.PROVIDER)
                    }
                    LinkRow("Voice keyboard", if (voiceKeyboard) "On" else "Off. It works in every app.") {
                        onOpen(Routes.VOICE_KEYBOARD)
                    }
                    if (KeyboardButton.AVAILABLE) {
                        LinkRow("Button at the keyboard", if (keyboardButton) "On" else "Off. It works with every keyboard.") {
                            onOpen(Routes.KEYBOARD_BUTTON)
                        }
                    }
                }

                Recent(settings, history, onOpen)
            }
        }
    }
}

/** What still has to be done before the microphone on the keyboard gives text. */
@Composable
private fun MissingSteps(
    settings: Settings, microphone: Boolean, voiceApp: VoiceApp?, hadFloatingButton: Boolean, onOpen: (String) -> Unit
) {
    val context = LocalContext.current
    val askForMicrophone = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        // Android stops asking after two refusals. Its settings are the only way left then.
        if (!granted) context.open(context.appPage())
    }
    Surface(
        Modifier.padding(horizontal = 16.dp).fillMaxWidth(),
        shape = RoundedCornerShape(24.dp),
        color = MaterialTheme.colorScheme.tertiaryContainer,
        contentColor = MaterialTheme.colorScheme.onTertiaryContainer
    ) {
        Column(Modifier.padding(vertical = 8.dp)) {
            if (!settings.isReady) {
                val name = settings.model.provider.displayName
                Missing(
                    if (settings.model.provider.keyUrl.isEmpty()) "Add your server's address" else "Add a key for $name",
                    "It is needed to turn speech into text."
                ) { onOpen(Routes.PROVIDER) }
            }
            if (!microphone) {
                Missing("Allow the microphone", "It is only on while the panel is open.") {
                    askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
                }
            }
            when (voiceApp) {
                null, VoiceApp.Mutype -> Unit
                VoiceApp.NotChosen -> Missing(
                    "Choose mutype for voice input", "Pick mutype in Android's list, then Always."
                ) { context.open(VoiceApp.question()) }
                is VoiceApp.Other -> Missing(
                    "${voiceApp.name} opens for voice input",
                    "To use mutype instead, tap here, then Open by default, then Clear default preferences."
                ) { context.open(context.appPage(voiceApp.packageName)) }
            }
            if (hadFloatingButton) {
                Missing(
                    "Turn on the voice keyboard",
                    "It replaces the floating button. It is only there when you ask for it, and writes the text for you."
                ) { onOpen(Routes.VOICE_KEYBOARD) }
            }
        }
    }
}

@Composable
private fun Missing(title: String, text: String, onClick: () -> Unit) = Row(
    Modifier.clickable(role = Role.Button, onClick = onClick).fillMaxWidth().padding(horizontal = 20.dp, vertical = 12.dp),
    horizontalArrangement = Arrangement.spacedBy(12.dp),
    verticalAlignment = Alignment.CenterVertically
) {
    Column(Modifier.weight(1f)) {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium)
    }
    AppIcon(R.drawable.ic_chevron, null, tint = MaterialTheme.colorScheme.onTertiaryContainer)
}

@Composable
private fun DictateButton(enabled: Boolean, onClick: () -> Unit) {
    val colors = MaterialTheme.colorScheme
    val content = if (enabled) colors.onPrimary else colors.onSurfaceVariant
    Surface(
        onClick, Modifier.padding(horizontal = 16.dp).fillMaxWidth(), enabled = enabled,
        shape = RoundedCornerShape(32.dp),
        color = if (enabled) colors.primary else colors.surfaceContainerHigh,
        contentColor = content
    ) {
        Column(
            Modifier.heightIn(min = 168.dp).padding(24.dp),
            verticalArrangement = Arrangement.SpaceBetween
        ) {
            Mark(56.dp, color = content)
            Column(Modifier.padding(top = 20.dp)) {
                Text("Dictate", style = MaterialTheme.typography.headlineMedium)
                Text("The text is copied when you are done.", style = MaterialTheme.typography.bodyMedium)
            }
        }
    }
}

@Composable
private fun Recent(settings: Settings, history: List<HistoryEntry>, onOpen: (String) -> Unit) = Column {
    Row(Modifier.fillMaxWidth().padding(start = 20.dp, end = 8.dp), verticalAlignment = Alignment.CenterVertically) {
        Text("Recent", Modifier.weight(1f).semantics { heading() }, style = MaterialTheme.typography.titleLarge)
        if (history.isNotEmpty()) TextButton({ onOpen(Routes.HISTORY) }) { Text("Show all") }
    }
    if (history.isEmpty()) {
        Note(
            if (settings.keepHistory) "Texts you dictate show up here. They stay on this phone."
            else "History is off. You can turn it on in Settings."
        )
    }
    history.take(3).forEach { HistoryRow(it, maxLines = 2, overflow = TextOverflow.Ellipsis) }
}
