package com.voiceinput.assistant.ui.guide

import android.Manifest
import android.app.Activity
import android.content.Intent
import android.speech.RecognizerIntent
import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.FilledTonalButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.LifecycleResumeEffect
import com.voiceinput.assistant.AppContainer
import com.voiceinput.assistant.R
import com.voiceinput.assistant.data.repository.Settings
import com.voiceinput.assistant.ui.VoiceApp
import com.voiceinput.assistant.ui.VoiceRecognitionActivityModern
import com.voiceinput.assistant.ui.appPage
import com.voiceinput.assistant.ui.components.AppIcon
import com.voiceinput.assistant.ui.components.IconAction
import com.voiceinput.assistant.ui.components.StepBars
import com.voiceinput.assistant.ui.components.VoiceBars
import com.voiceinput.assistant.ui.components.open
import com.voiceinput.assistant.ui.hasMicrophone
import com.voiceinput.assistant.ui.settings.ProviderPicker
import kotlinx.coroutines.delay

private const val STEPS = 5

/** Explains the app and sets it up. Everything can be skipped, and Home says what is left. */
@Composable
fun GuideScreen(container: AppContainer, settings: Settings, onFinish: () -> Unit) {
    val context = LocalContext.current
    var step by rememberSaveable { mutableIntStateOf(0) }
    var microphone by remember { mutableStateOf(context.hasMicrophone()) }
    var voiceApp by remember { mutableStateOf(VoiceApp.current(context)) }
    LifecycleResumeEffect(Unit) {
        microphone = context.hasMicrophone()
        voiceApp = VoiceApp.current(context)
        onPauseOrDispose {}
    }
    BackHandler(step > 0) { step-- }

    Column(
        Modifier.fillMaxSize().safeDrawingPadding().imePadding(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Row(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().heightIn(min = 56.dp).padding(start = 24.dp, end = 12.dp, top = 8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            StepBars(step, STEPS)
            Box(Modifier.weight(1f))
            if (step < STEPS - 1) TextButton(onFinish) { Text("Skip the guide") }
        }

        AnimatedContent(
            step, Modifier.weight(1f).widthIn(max = 640.dp).fillMaxWidth(),
            transitionSpec = {
                val direction = if (targetState > initialState) 1 else -1
                (slideInHorizontally { it / 4 * direction } + fadeIn()) togetherWith
                    (slideOutHorizontally { -it / 4 * direction } + fadeOut())
            },
            label = "step"
        ) { shown ->
            Column(
                Modifier.verticalScroll(rememberScrollState()).padding(vertical = 16.dp),
                verticalArrangement = Arrangement.spacedBy(20.dp)
            ) {
                when (shown) {
                    0 -> Welcome()
                    1 -> ChooseProvider(container, settings)
                    2 -> AllowMicrophone(settings, microphone) { microphone = it }
                    3 -> ChooseVoiceApp(voiceApp) { voiceApp = VoiceApp.current(context) }
                    4 -> TryIt(settings, microphone)
                }
            }
        }

        Row(
            Modifier.widthIn(max = 640.dp).fillMaxWidth().padding(horizontal = 24.dp, vertical = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp)
        ) {
            if (step > 0) TextButton({ step-- }, Modifier.heightIn(min = 56.dp)) { Text("Back") }
            val finished = when (step) {
                1 -> settings.isReady
                2 -> microphone
                3 -> voiceApp is VoiceApp.Mutype
                else -> true
            }
            val next: () -> Unit = { if (step < STEPS - 1) step++ else onFinish() }
            val size = Modifier.weight(1f).heightIn(min = 56.dp)
            when {
                // The way past a step must not look like the way through it.
                !finished -> FilledTonalButton(next, size) { Text("Do this later") }
                step == 0 -> Button(next, size) { Text("Set up mutype") }
                step == STEPS - 1 -> Button(next, size) { Text("Finish") }
                else -> Button(next, size) { Text("Next") }
            }
        }
    }
}

@Composable
private fun Title(title: String, text: String) = Column(
    Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(8.dp)
) {
    Text(title, Modifier.semantics { heading() }, style = MaterialTheme.typography.displaySmall)
    Text(text, style = MaterialTheme.typography.bodyLarge, color = MaterialTheme.colorScheme.onSurfaceVariant)
}

@Composable
private fun ColumnScope.Welcome() {
    Title("Talk instead of typing", "mutype writes down what you say, in the app you are already using.")
    Demo()
    Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Fact(R.drawable.ic_mic, "Tap the microphone on your keyboard", "mutype opens and listens at once.")
        Fact(R.drawable.ic_check, "Tap Done when you have finished", "The text lands where you were writing.")
        Fact(R.drawable.ic_settings, "Pick who turns speech into text", "Use your own key from Groq, OpenAI, Google and others.")
    }
}

@Composable
private fun Fact(icon: Int, title: String, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    AppIcon(icon, null, tint = MaterialTheme.colorScheme.primary)
    Column {
        Text(title, style = MaterialTheme.typography.titleMedium)
        Text(text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
    }
}

private const val SPOKEN = "Running ten minutes late. Order me a coffee, please."

/** A message that is spoken and then written, once. */
@Composable
private fun Demo() {
    var written by rememberSaveable { mutableIntStateOf(0) }
    var level by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        if (written > 0) return@LaunchedEffect
        // Loud and quiet, as in a sentence with nine words.
        for (loud in listOf(.5f, .9f, .4f, .7f, .1f, .8f, .6f, .95f, .3f, .1f, .7f, .85f, .5f, .9f, .4f, .75f, .6f, .2f, .8f, .5f, .1f)) {
            level = loud
            delay(130)
        }
        level = 0f
        delay(300)
        while (written < SPOKEN.length) {
            written++
            delay(18)
        }
    }
    Surface(
        Modifier.padding(horizontal = 24.dp).fillMaxWidth()
            .clearAndSetSemantics {},
        shape = RoundedCornerShape(topStart = 28.dp, topEnd = 28.dp, bottomStart = 28.dp, bottomEnd = 6.dp),
        color = MaterialTheme.colorScheme.primary,
        contentColor = MaterialTheme.colorScheme.onPrimary
    ) {
        Box(Modifier.heightIn(min = 116.dp).padding(20.dp), contentAlignment = Alignment.CenterStart) {
            if (written == 0) {
                VoiceBars({ level }, waiting = false, height = 64.dp, color = MaterialTheme.colorScheme.onPrimary)
            } else {
                // The part that isn't written yet takes its place too, so nothing jumps.
                Text(SPOKEN, color = MaterialTheme.colorScheme.primary, style = MaterialTheme.typography.titleLarge)
                Text(SPOKEN.take(written), Modifier.fillMaxWidth(), style = MaterialTheme.typography.titleLarge)
            }
        }
    }
}

@Composable
private fun ColumnScope.ChooseProvider(container: AppContainer, settings: Settings) {
    Title(
        "Choose who listens",
        "A provider turns your speech into text. Get a key on its website and paste it here. Groq is a good start: it is fast and has a free plan."
    )
    ProviderPicker(container, settings)
}

@Composable
private fun ColumnScope.AllowMicrophone(settings: Settings, allowed: Boolean, onResult: (Boolean) -> Unit) {
    val context = LocalContext.current
    var refused by rememberSaveable { mutableStateOf(false) }
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) {
        refused = !it
        onResult(it)
    }
    Title("Allow the microphone", "It is on only while mutype says Listening, and never in the background.")
    Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        Fact(R.drawable.ic_mic, "Kept in memory", "The recording is never saved on your phone.")
        Fact(R.drawable.ic_share, "Sent to one place", "Only ${settings.model.provider.displayName.replaceFirst("Your", "your")} gets it, to turn it into text.")
        if (allowed) {
            Done("The microphone is allowed")
        } else {
            Button({ ask.launch(Manifest.permission.RECORD_AUDIO) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                Text("Allow microphone")
            }
            if (refused) {
                Text("If Android no longer asks, you can allow it in the app's settings, under Permissions.")
                FilledTonalButton({ context.open(context.appPage()) }) { Text("Open settings") }
            }
        }
    }
}

@Composable
private fun ColumnScope.ChooseVoiceApp(voiceApp: VoiceApp, onAnswered: () -> Unit) {
    val context = LocalContext.current
    val ask = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { onAnswered() }
    Title("Make it your voice app", "Then mutype opens when you tap the microphone on your keyboard or in an app.")
    Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) {
        when (voiceApp) {
            VoiceApp.Mutype -> Done("mutype opens for voice input")
            VoiceApp.NotChosen -> {
                Ordered(1, "Tap the button below. Android shows a list of apps.")
                Ordered(2, "Choose mutype.")
                Ordered(3, "Tap Always. mutype opens, and you can tap Cancel.")
                Button({ ask.launch(VoiceApp.question()) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Choose voice app")
                }
            }
            is VoiceApp.Other -> {
                Text("Right now, ${voiceApp.name} opens instead.")
                Ordered(1, "Tap the button below to open Android's page about ${voiceApp.name}.")
                Ordered(2, "Tap Open by default, then Clear default preferences.")
                Ordered(3, "Come back here and choose mutype.")
                Button({ context.open(context.appPage(voiceApp.packageName)) }, Modifier.fillMaxWidth().heightIn(min = 52.dp)) {
                    Text("Open ${voiceApp.name} settings")
                }
            }
        }
        Text(
            "Your keyboard has to let another app listen. SwiftKey does. Gboard and Samsung Keyboard use their own voice typing, but the floating button in Settings works with every keyboard.",
            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}

@Composable
private fun ColumnScope.TryIt(settings: Settings, microphone: Boolean) {
    val context = LocalContext.current
    var text by rememberSaveable { mutableStateOf("") }
    val dictate = rememberLauncherForActivityResult(ActivityResultContracts.StartActivityForResult()) { result ->
        val heard = result.data?.getStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS)?.firstOrNull()
        if (result.resultCode == Activity.RESULT_OK && heard != null) text = "$text $heard".trim()
    }
    val start = { dictate.launch(Intent(context, VoiceRecognitionActivityModern::class.java)) }
    Title("Try it", "Tap the microphone, say something, then tap Done.")
    OutlinedTextField(
        text, { text = it }, Modifier.fillMaxWidth().padding(horizontal = 24.dp),
        placeholder = { Text("What you say shows up here") },
        trailingIcon = { IconAction(R.drawable.ic_mic, "Dictate", start) },
        minLines = 4, shape = RoundedCornerShape(24.dp)
    )
    Column(Modifier.padding(horizontal = 24.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        when {
            text.isNotEmpty() -> Done("That's it. It works the same way in your other apps.")
            !settings.isReady -> Text("This needs a key first. Go back to add one, or do it later from the start page.")
            !microphone -> Text("Android will ask for the microphone the first time.")
        }
    }
}

@Composable
private fun Ordered(number: Int, text: String) = Row(horizontalArrangement = Arrangement.spacedBy(16.dp)) {
    Text("$number", Modifier.widthIn(min = 16.dp), style = MaterialTheme.typography.titleMedium, color = MaterialTheme.colorScheme.primary)
    Text(text, Modifier.weight(1f))
}

@Composable
private fun Done(text: String) = Surface(
    Modifier.fillMaxWidth(), shape = RoundedCornerShape(20.dp),
    color = MaterialTheme.colorScheme.primaryContainer, contentColor = MaterialTheme.colorScheme.onPrimaryContainer
) {
    Row(Modifier.padding(16.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        AppIcon(R.drawable.ic_check, null, tint = MaterialTheme.colorScheme.onPrimaryContainer)
        Text(text, style = MaterialTheme.typography.titleMedium)
    }
}
