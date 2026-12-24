package com.voiceinput.assistant.ui.overlay

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.navigationBars
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.material3.Button
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voiceinput.assistant.data.model.Fix
import com.voiceinput.assistant.data.repository.Settings
import com.voiceinput.assistant.data.repository.VoiceSession

/** What the voice keyboard shows in the place of keys. */
@Composable
fun KeyboardPanel(
    session: VoiceSession?,
    password: Boolean,
    lostField: Boolean,
    settings: Settings,
    choosingLanguage: Boolean,
    onChooseLanguage: (Boolean) -> Unit,
    onLanguages: (List<String>) -> Unit,
    onStart: () -> Unit,
    onDone: () -> Unit,
    onRetry: () -> Unit,
    onFix: (Fix) -> Unit,
    onCancel: () -> Unit
) = Surface(
    Modifier.fillMaxWidth(),
    color = MaterialTheme.colorScheme.surfaceContainerLow,
    contentColor = MaterialTheme.colorScheme.onSurface
) {
    // About as tall as a keyboard, so that the app behind it doesn't jump when they take turns.
    val height = minOf(264, LocalConfiguration.current.screenHeightDp / 2).dp
    Box(
        Modifier.windowInsetsPadding(WindowInsets.navigationBars).heightIn(min = height),
        contentAlignment = Alignment.Center
    ) {
        Column(Modifier.widthIn(max = 520.dp).fillMaxWidth()) {
            if (session != null && lostField) {
                Text("Tap the text field again to have the text written there.", Modifier.padding(start = 20.dp, top = 16.dp, end = 20.dp))
            }
            when {
                session != null -> Dictation(
                    session, session.state.collectAsStateWithLifecycle().value, settings, choosingLanguage,
                    onChooseLanguage, onLanguages, onDone, onRetry, onRestart = onStart, onFix, onCancel
                )
                password -> Resting("mutype doesn't listen in password fields.", null, onCancel)
                else -> Resting("Ready when you are.", onStart, onCancel)
            }
        }
    }
}

/** Not listening. Seen for passwords, and when Android has no other keyboard to go back to. */
@Composable
private fun Resting(text: String, onStart: (() -> Unit)?, onLeave: () -> Unit) = Column(
    Modifier.fillMaxWidth().padding(24.dp),
    verticalArrangement = Arrangement.spacedBy(12.dp),
    horizontalAlignment = Alignment.CenterHorizontally
) {
    Text(text, style = MaterialTheme.typography.titleMedium)
    if (onStart != null) Button(onStart, Modifier.heightIn(min = 52.dp).widthIn(min = 160.dp)) { Text("Tap to speak") }
    TextButton(onLeave, Modifier.heightIn(min = 48.dp)) { Text("Back to my keyboard") }
}
