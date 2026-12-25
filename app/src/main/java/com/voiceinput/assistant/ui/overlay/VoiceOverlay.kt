package com.voiceinput.assistant.ui.overlay

import androidx.activity.compose.BackHandler
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.MutableTransitionState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.voiceinput.assistant.R
import com.voiceinput.assistant.data.model.Fix
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.model.TranscriptionResult
import com.voiceinput.assistant.data.repository.Settings
import com.voiceinput.assistant.data.repository.VoiceSession
import com.voiceinput.assistant.ui.components.AppIcon
import com.voiceinput.assistant.ui.components.LanguageList
import com.voiceinput.assistant.ui.components.VoiceBars

private val REFUSED = TranscriptionResult.Error(
    "Microphone access is off.\nAllow it to dictate.", fix = Fix.MICROPHONE_PERMISSION
)

@Composable
fun VoiceOverlay(
    session: VoiceSession?,
    microphoneRefused: Boolean,
    settings: Settings,
    onLanguages: (List<String>) -> Unit,
    onDone: () -> Unit,
    onRetry: () -> Unit,
    onRestart: () -> Unit,
    onFix: (Fix) -> Unit,
    onCancel: () -> Unit
) {
    val state = session?.state?.collectAsStateWithLifecycle()?.value ?: if (microphoneRefused) REFUSED else null
    var choosingLanguage by rememberSaveable { mutableStateOf(false) }
    val recording = state is TranscriptionResult.Recording
    BackHandler { if (choosingLanguage) choosingLanguage = false else onCancel() }

    val shown = remember { MutableTransitionState(false) }.apply { targetState = state != null }
    val dim by animateFloatAsState(if (state != null) 0.45f else 0f, label = "dim")

    Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = dim))) {
        // Tapping outside the panel means done, so that nobody has to look for a button.
        Box(
            Modifier.fillMaxSize().clearAndSetSemantics {}.clickable(
                remember { MutableInteractionSource() }, indication = null, enabled = state != null
            ) {
                when {
                    choosingLanguage -> choosingLanguage = false
                    recording -> onDone()
                    state !is TranscriptionResult.Processing -> onCancel()
                }
            }
        )
        AnimatedVisibility(
            shown,
            Modifier.align(Alignment.BottomCenter).windowInsetsPadding(WindowInsets.safeDrawing).padding(12.dp),
            enter = slideInVertically { it / 2 }
        ) {
            Surface(
                Modifier.widthIn(max = 520.dp).fillMaxWidth(),
                shape = RoundedCornerShape(32.dp),
                color = MaterialTheme.colorScheme.surfaceContainerLow,
                contentColor = MaterialTheme.colorScheme.onSurface
            ) {
                Column(Modifier.animateContentSize()) {
                    Dictation(
                        session, state, settings, choosingLanguage, { choosingLanguage = it },
                        onLanguages, onDone, onRetry, onRestart, onFix, onCancel
                    )
                }
            }
        }
    }
}

/** What the panel says, both on top of an app and in the place of the keyboard. */
@Composable
internal fun Dictation(
    session: VoiceSession?,
    state: TranscriptionResult?,
    settings: Settings,
    choosingLanguage: Boolean,
    onChooseLanguage: (Boolean) -> Unit,
    onLanguages: (List<String>) -> Unit,
    onDone: () -> Unit,
    onRetry: () -> Unit,
    onRestart: () -> Unit,
    onFix: (Fix) -> Unit,
    onCancel: () -> Unit
) {
    val recording = state is TranscriptionResult.Recording
    val haptics = LocalHapticFeedback.current
    LaunchedEffect(session, recording) {
        if (session != null) haptics.performHapticFeedback(HapticFeedbackType.LongPress)
        if (!recording) onChooseLanguage(false)
    }
    when {
        state == null -> Unit
        choosingLanguage -> LanguageChoice(settings, onLanguages) { onChooseLanguage(false) }
        state is TranscriptionResult.Error -> Message(
            state.message,
            action = when {
                state.canRetry -> "Try again" to onRetry
                state.fix != null -> "Open settings" to { onFix(state.fix) }
                else -> "Try again" to onRestart
            },
            onClose = onCancel
        )
        // A text closes the panel, so what is left here is one without words.
        state is TranscriptionResult.Success && state.text.isEmpty() ->
            Message("No words were heard.\nSpeak a little closer to the phone.", "Try again" to onRestart, onCancel)
        session != null -> Listening(
            session, settings, waiting = !recording,
            onLanguage = { onChooseLanguage(true) }, onDone, onCancel
        )
    }
}

@Composable
private fun Listening(
    session: VoiceSession,
    settings: Settings,
    waiting: Boolean,
    onLanguage: () -> Unit,
    onDone: () -> Unit,
    onCancel: () -> Unit
) {
    val seconds by session.seconds.collectAsStateWithLifecycle()
    // The language doesn't fit between the buttons then.
    val largeText = LocalDensity.current.fontScale > 1.3f
    Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Row(
            Modifier.fillMaxWidth().heightIn(min = 48.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                if (waiting) "Transcribing" else "Listening",
                Modifier.weight(1f).semantics { liveRegion = LiveRegionMode.Polite },
                style = MaterialTheme.typography.titleLarge
            )
            if (!waiting) {
                val left = session.maxSeconds - seconds
                Text(
                    if (left <= 15) "${clock(left)} left" else clock(seconds),
                    style = MaterialTheme.typography.bodyLarge.copy(fontFeatureSettings = "tnum"),
                    color = if (left <= 15) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }
        VoiceBars({ session.level.value }, waiting)
        if (largeText && !waiting) LanguageChip(settings, onLanguage)
        Row(
            Modifier.fillMaxWidth(),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            FilledTonalButton(onCancel, Modifier.heightIn(min = 52.dp)) { Text("Cancel") }
            if (!waiting) {
                Box(Modifier.weight(1f)) { if (!largeText) LanguageChip(settings, onLanguage) }
                Button(onDone, Modifier.heightIn(min = 52.dp).widthIn(min = 112.dp)) { Text("Done") }
            }
        }
    }
}

@Composable
private fun LanguageChip(settings: Settings, onClick: () -> Unit) = AssistChip(
    onClick,
    label = { Text(Languages.short(settings.languages), maxLines = 1, overflow = TextOverflow.Ellipsis) },
    modifier = Modifier.heightIn(min = 52.dp),
    trailingIcon = { AppIcon(R.drawable.ic_expand, "Change language") },
    shape = CircleShape
)

@Composable
private fun LanguageChoice(settings: Settings, onChange: (List<String>) -> Unit, onClose: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().padding(start = 20.dp, end = 12.dp, top = 12.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Column(Modifier.weight(1f)) {
            Text("Languages", style = MaterialTheme.typography.titleLarge)
            Text("Still listening", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
        Button(onClose) { Text("Use") }
    }
    LanguageList(settings.languages, settings.model.provider, onChange, Modifier.heightIn(max = minOf(360, LocalConfiguration.current.screenHeightDp / 2).dp))
}

@Composable
private fun Message(message: String, action: Pair<String, () -> Unit>, onClose: () -> Unit) =
    Column(
        Modifier.verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.spacedBy(20.dp)
    ) {
        Column(
            Modifier.semantics(mergeDescendants = true) { liveRegion = LiveRegionMode.Assertive },
            verticalArrangement = Arrangement.spacedBy(4.dp)
        ) {
            Text(message.substringBefore('\n'), style = MaterialTheme.typography.titleLarge)
            if ('\n' in message) {
                Text(message.substringAfter('\n'), color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            FilledTonalButton(onClose, Modifier.heightIn(min = 52.dp)) { Text("Close") }
            Button(action.second, Modifier.heightIn(min = 52.dp)) { Text(action.first) }
        }
    }

private fun clock(seconds: Int) = "%d:%02d".format(seconds / 60, seconds % 60)
