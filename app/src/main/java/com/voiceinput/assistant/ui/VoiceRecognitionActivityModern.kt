package com.voiceinput.assistant.ui

import android.Manifest
import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Bundle
import android.speech.RecognizerIntent
import android.view.HapticFeedbackConstants
import android.view.View
import android.view.WindowManager
import android.widget.TextView
import android.widget.Toast
import androidx.activity.addCallback
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.lifecycle.lifecycleScope
import com.google.android.material.floatingactionbutton.FloatingActionButton
import com.voiceinput.assistant.container
import com.voiceinput.assistant.R
import com.voiceinput.assistant.data.model.TranscriptionResult
import com.voiceinput.assistant.viewmodels.MainViewModel
import kotlinx.coroutines.launch

/** The overlay that records right away. Tap it to stop, or the cross to throw the recording away. */
class VoiceRecognitionActivityModern : AppCompatActivity() {

    private val viewModel: MainViewModel by viewModels { container.mainViewModel }

    private lateinit var audioVisualizer: AudioVisualizerView
    private lateinit var statusText: TextView

    private val askForMicrophone =
        registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
            if (granted) {
                startRecording()
            } else {
                showErrorAndClose("Microphone access is off.\nAllow it in Android settings.")
            }
        }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        window.addFlags(
            WindowManager.LayoutParams.FLAG_DIM_BEHIND or
                // Nobody touches the screen while talking, so keep it from turning off.
                WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON
        )
        window.attributes = window.attributes.apply { dimAmount = 0.7f }

        setContentView(R.layout.activity_voice_recognition_modern)
        audioVisualizer = findViewById(R.id.audioVisualizer)
        statusText = findViewById(R.id.statusText)

        findViewById<FloatingActionButton>(R.id.btnCancel).setOnClickListener { cancelAndClose() }
        audioVisualizer.setOnClickListener { onOverlayTapped() }
        findViewById<View>(android.R.id.content).setOnClickListener { onOverlayTapped() }

        onBackPressedDispatcher.addCallback(this) { cancelAndClose() }

        observeViewModel()

        // After a rotation the dictation is still going, so leave it alone.
        if (viewModel.transcriptionState.value == null) {
            when {
                !viewModel.isConfigured() ->
                    showErrorAndClose("No API key yet.\nAdd one in Settings.")
                hasMicrophonePermission() -> startRecording()
                // After a rotation the question is already on the screen.
                savedInstanceState == null -> askForMicrophone.launch(Manifest.permission.RECORD_AUDIO)
            }
        }
    }

    override fun onStop() {
        super.onStop()
        // Never keep listening after the user has gone somewhere else. What was said is still transcribed.
        if (!isChangingConfigurations) viewModel.stopRecording()
    }

    private fun hasMicrophonePermission() =
        ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) ==
            PackageManager.PERMISSION_GRANTED

    private fun startRecording() {
        viewModel.startRecording()
        audioVisualizer.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
    }

    private fun onOverlayTapped() {
        val state = viewModel.transcriptionState.value
        when {
            state is TranscriptionResult.Recording -> viewModel.stopRecording()
            state is TranscriptionResult.Error && state.canRetry -> viewModel.retry()
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.transcriptionState.collect { result ->
                if (result is TranscriptionResult.Recording) {
                    audioVisualizer.startAnimation()
                } else {
                    audioVisualizer.stopAnimation()
                }
                when (result) {
                    null, is TranscriptionResult.Recording -> statusText.visibility = View.GONE
                    is TranscriptionResult.Processing -> showStatus("Processing...")
                    is TranscriptionResult.Success ->
                        if (result.text.isEmpty()) showErrorAndClose("No speech detected") else deliver(result.text)
                    is TranscriptionResult.Error ->
                        if (result.canRetry) {
                            showStatus("${result.message}\nTap to try again.")
                        } else {
                            showErrorAndClose(result.message)
                        }
                }
            }
        }
    }

    /** Gives the text to the app that asked for it, or puts it on the clipboard if no app did. */
    private fun deliver(text: String) {
        if (callingActivity != null) {
            val result = Intent()
                .putStringArrayListExtra(RecognizerIntent.EXTRA_RESULTS, arrayListOf(text))
                .putExtra("transcribed_text", text)
            setResult(Activity.RESULT_OK, result)
        } else {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            clipboard.setPrimaryClip(ClipData.newPlainText("Voice input", text))
            Toast.makeText(this, "Copied. Paste it where you want it.", Toast.LENGTH_SHORT).show()
        }
        close()
    }

    private fun cancelAndClose() {
        viewModel.cancel()
        setResult(Activity.RESULT_CANCELED)
        close()
    }

    private fun close() {
        finish()
        overridePendingTransition(android.R.anim.fade_in, android.R.anim.fade_out)
    }

    private fun showStatus(message: String) {
        statusText.text = message
        statusText.visibility = View.VISIBLE
    }

    private fun showErrorAndClose(message: String) {
        showStatus(message)
        statusText.postDelayed({ if (!isFinishing) finish() }, 3000)
    }
}
