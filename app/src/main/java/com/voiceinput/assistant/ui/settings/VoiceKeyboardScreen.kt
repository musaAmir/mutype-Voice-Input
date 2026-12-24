package com.voiceinput.assistant.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.services.VoiceKeyboard
import com.voiceinput.assistant.ui.components.Done
import com.voiceinput.assistant.ui.components.Ordered
import com.voiceinput.assistant.ui.components.ScrollingScreen
import com.voiceinput.assistant.ui.components.open

/** Explains the voice keyboard, leads to where it is turned on, and has a field to try it in. */
@Composable
fun VoiceKeyboardScreen(config: ConfigurationManager, onBack: () -> Unit) =
    ScrollingScreen("Voice keyboard", onBack) {
        val context = LocalContext.current
        var on by remember { mutableStateOf(VoiceKeyboard.isOn(context)) }
        LifecycleResumeEffect(Unit) {
            on = VoiceKeyboard.isOn(context)
            onPauseOrDispose {}
        }
        // Whoever had the old floating button now knows what took its place.
        LaunchedEffect(Unit) { config.forgetFloatingButton() }

        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("A keyboard with a microphone instead of keys. Switch to it in any app and speak. mutype writes the text where the cursor is, and your own keyboard comes back.")

            if (on) {
                Done("The voice keyboard is on")
                Heading("How to use it")
                Ordered(1, "Tap a text field, so that your keyboard opens.")
                Ordered(2, "Tap the small keyboard icon at the bottom of the screen, and choose mutype. It listens at once.")
                Ordered(3, "Tap Done when you have finished.")
                Text("No icon? On many keyboards you can hold down the space bar or the globe key instead.")
                TryIt()
            } else {
                Ordered(1, "Tap the button below to open Android's list of keyboards.")
                Ordered(2, "Turn on the switch for mutype. Android shows two messages. Tap OK on both. The first one is explained below.")
                Ordered(3, "Come back here to try it.")
                Button({ context.open(VoiceKeyboard.settingsScreen()) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Open keyboard settings")
                }
            }

            Heading("What mutype can see")
            Text("Android warns that a keyboard may collect all the text you type. It says so about every keyboard. This one has no keys, so there is no typing to collect. It looks at the character on each side of the cursor to get the spaces right, and at the last few before it to check that the text arrived. They are never saved or sent. It doesn't listen in password fields.")

            if (on) {
                FilledTonalButton({ context.open(VoiceKeyboard.settingsScreen()) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Turn off in keyboard settings")
                }
            }
        }
    }

@Composable
private fun TryIt() {
    val context = LocalContext.current
    val field = remember { FocusRequester() }
    var text by rememberSaveable { mutableStateOf("") }
    OutlinedTextField(
        text, { text = it }, Modifier.fillMaxWidth().focusRequester(field),
        placeholder = { Text("Try it here") }, minLines = 2, shape = RoundedCornerShape(24.dp)
    )
    Button({ field.requestFocus(); VoiceKeyboard.choose(context) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text("Choose keyboard")
    }
}
