package com.voiceinput.assistant.ui.settings

import android.os.Build
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.services.KeyboardButton
import com.voiceinput.assistant.services.KeyboardButtonService
import com.voiceinput.assistant.ui.appPage
import com.voiceinput.assistant.ui.components.Done
import com.voiceinput.assistant.ui.components.Ordered
import com.voiceinput.assistant.ui.components.ScrollingScreen
import com.voiceinput.assistant.ui.components.open

/** Explains the button at the keyboard, and leads to the place in Android's settings where it is turned on. */
@Composable
fun KeyboardButtonScreen(config: ConfigurationManager, onBack: () -> Unit) =
    ScrollingScreen("Button at the keyboard", onBack) {
        val context = LocalContext.current
        var on by remember { mutableStateOf(KeyboardButton.isOn(context)) }
        LifecycleResumeEffect(Unit) {
            on = KeyboardButton.isOn(context)
            onPauseOrDispose {}
        }
        // Whoever had the old floating button now knows what took its place.
        LaunchedEffect(Unit) { config.forgetFloatingButton() }

        Column(
            Modifier.padding(horizontal = 20.dp, vertical = 8.dp),
            verticalArrangement = Arrangement.spacedBy(16.dp)
        ) {
            Text("A button shows up when your keyboard opens, in any app. Tap it, speak, and the text is written where the cursor is. It goes away with the keyboard.")

            if (on) {
                Done("The button is on")
                Text("You can drag it, and it stays where you put it. Put it on top of the keyboard's own microphone, and that is where you tap to dictate with mutype.")
                FilledTonalButton({ KeyboardButtonService.turnOff(); on = false }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Turn off")
                }
            } else {
                Ordered(1, "Tap the button below to open Android's accessibility settings.")
                Ordered(2, "Tap mutype. It may be under Downloaded apps or Installed apps.")
                Ordered(3, "Turn it on, and tap Allow.")
                Button({ context.open(KeyboardButton.settingsScreen(context)) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Open accessibility settings")
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) RestrictedSetting()
            }

            Heading("What mutype can see")
            Text("Android warns that the app can see and control your screen. mutype uses this to notice that the keyboard is open, and to write in the field you are in. What is on your screen is never saved or sent. The button doesn't show up for passwords.")
        }
    }

/** Android 13 and later: apps that don't come from a store need one more yes. */
@Composable
private fun RestrictedSetting() {
    val context = LocalContext.current
    Heading("If mutype is gray, or Android says Restricted setting")
    Text("Android does this with apps that don't come from an app store. Try to turn mutype on first, or the choice below isn't there.")
    Ordered(1, "Open the app info.")
    Ordered(2, "Tap the three dots in the corner, then Allow restricted settings.")
    Ordered(3, "Come back here and turn mutype on.")
    FilledTonalButton({ context.open(context.appPage()) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
        Text("Open app info")
    }
}

@Composable
internal fun Heading(text: String) = Text(
    text, Modifier.padding(top = 12.dp).semantics { heading() }, style = MaterialTheme.typography.titleLarge
)
