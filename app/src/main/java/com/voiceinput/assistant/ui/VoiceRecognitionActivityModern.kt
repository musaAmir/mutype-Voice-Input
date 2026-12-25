package com.voiceinput.assistant.ui

import android.Manifest
import android.app.Activity
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import com.voiceinput.assistant.container
import com.voiceinput.assistant.data.model.Fix
import com.voiceinput.assistant.data.model.TranscriptionResult
import com.voiceinput.assistant.services.KeyboardButtonService
import com.voiceinput.assistant.ui.components.copy
import com.voiceinput.assistant.ui.overlay.OverlayViewModel
import com.voiceinput.assistant.ui.overlay.VoiceOverlay
import com.voiceinput.assistant.ui.theme.MutypeTheme
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.launch

/**
 * The panel that opens when a keyboard or an app asks for voice input. It listens at once and
 * gives the text back to whoever asked. The name is explained in the manifest.
 */
class VoiceRecognitionActivityModern : ComponentActivity() {

    private val viewModel: OverlayViewModel by viewModels {
        viewModelFactory { initializer { OverlayViewModel(container.dictations) } }
    }

    /** Saved, or the panel would be empty after a rotation. */
    private var microphoneRefused by mutableStateOf(false)

    private val askForMicrophone =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) viewModel.start() else microphoneRefused = true
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        microphoneRefused = savedInstanceState?.getBoolean(REFUSED) ?: false
        enableEdgeToEdge()
        // Nobody touches the screen while talking, so keep it from turning off.
        window.addFlags(WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON)
        // The keyboard stays open behind the panel, so that the user is back where they were afterwards.
        if (intent.getBooleanExtra(KEYBOARD_BUTTON, false)) window.addFlags(WindowManager.LayoutParams.FLAG_ALT_FOCUSABLE_IM)

        setContent {
            val settings by container.configuration.settings.collectAsStateWithLifecycle()
            val session by viewModel.session.collectAsStateWithLifecycle()
            MutypeTheme(settings) {
                VoiceOverlay(
                    session = session,
                    microphoneRefused = microphoneRefused,
                    settings = settings,
                    onLanguages = {
                        container.configuration.setLanguages(it)
                        session?.setLanguages(it)
                    },
                    onDone = viewModel::stop,
                    onRetry = viewModel::retry,
                    onRestart = viewModel::start,
                    onFix = ::fix,
                    onCancel = ::cancel
                )
            }
        }

        // Not tied to the screen being visible: the text is delivered even if the user looks away.
        @OptIn(ExperimentalCoroutinesApi::class)
        lifecycleScope.launch {
            viewModel.session.filterNotNull().flatMapLatest { it.state }.collect { result ->
                if (result is TranscriptionResult.Success && result.text.isNotEmpty()) deliver(result.text)
            }
        }

        // After a rotation the dictation is still going, so leave it alone.
        if (viewModel.session.value == null) {
            when {
                // Without a key it says so, which is better than first asking for the microphone.
                hasMicrophone() || !container.configuration.settings.value.isReady -> viewModel.start()
                // After a rotation the question is already on the screen.
                savedInstanceState == null -> askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        outState.putBoolean(REFUSED, microphoneRefused)
    }

    /** The button at the keyboard was tapped while the panel is still there. */
    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        setIntent(intent)
        when (viewModel.state) {
            is TranscriptionResult.Recording -> viewModel.stop()
            is TranscriptionResult.Error, is TranscriptionResult.Success -> viewModel.start()
            else -> Unit
        }
    }

    override fun onStop() {
        super.onStop()
        // Never keep listening after the user has gone somewhere else. What was said is still transcribed.
        if (!isChangingConfigurations) viewModel.stop()
    }

    /** Gives the text to whoever asked for it, or puts it on the clipboard if nobody did. */
    private fun deliver(text: String) {
        if (isFinishing) return
        if (callingActivity != null) {
            val result = Intent()
                .putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(text))
                .putExtra(RecognizerIntent.EXTRA_CONFIDENCE_SCORES, floatArrayOf(1f))
                .putExtra("transcribed_text", text)
            setResult(Activity.RESULT_OK, result)
        } else if (!intent.getBooleanExtra(KEYBOARD_BUTTON, false) || !KeyboardButtonService.write(text)) {
            copy(text, "Copied. Paste it where you want it.")
        }
        close()
    }

    private fun fix(fix: Fix) {
        startActivity(
            when (fix) {
                Fix.PROVIDER_SETTINGS -> MainActivity.openProvider(this)
                Fix.MICROPHONE_PERMISSION -> appPage()
            }
        )
        cancel()
    }

    private fun cancel() {
        setResult(Activity.RESULT_CANCELED)
        close()
    }

    private fun close() {
        finish()
        @Suppress("DEPRECATION") // The replacement needs Android 14.
        overridePendingTransition(0, android.R.anim.fade_out)
    }

    companion object {
        private const val REFUSED = "microphone_refused"
        private const val KEYBOARD_BUTTON = "keyboard_button"

        /** Opens the panel, whose text is then written in the field in use. */
        fun fromKeyboardButton(context: Context): Intent = Intent(context, VoiceRecognitionActivityModern::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(KEYBOARD_BUTTON, true)
    }
}
