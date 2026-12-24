package com.voiceinput.assistant.ui

import android.app.Activity
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.view.View
import android.widget.Toast
import androidx.activity.viewModels
import androidx.appcompat.app.AppCompatActivity
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.databinding.ActivityMainBinding
import com.voiceinput.assistant.services.FloatingButton
import com.voiceinput.assistant.viewmodels.MainViewModel
import dagger.hilt.android.AndroidEntryPoint
import javax.inject.Inject

@AndroidEntryPoint
class MainActivity : AppCompatActivity() {

    private lateinit var binding: ActivityMainBinding
    private val viewModel: MainViewModel by viewModels()

    @Inject
    lateinit var configManager: ConfigurationManager

    private var waitingForPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        setupClickListeners()
        setupFloatingSwitch()
    }

    override fun onResume() {
        super.onResume()
        // Update configuration display when returning from settings
        updateConfigDisplay()
        updateFloatingSwitch()
    }

    private fun setupClickListeners() {
        binding.btnMicrophone.setOnClickListener {
            startDictation()
        }
        binding.btnSettings.setOnClickListener {
            startActivity(Intent(this, SettingsActivity::class.java))
        }
        
        // Implement copy button
        binding.btnCopy.setOnClickListener {
            copyTranscribedText()
        }
        
        // Implement clear button
        binding.btnClear.setOnClickListener {
            clearTranscribedText()
        }
    }
    
    private fun copyTranscribedText() {
        val transcribedText = binding.tvTranscribedText.text.toString()
        if (transcribedText.isNotEmpty()) {
            val clipboard = getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
            val clip = ClipData.newPlainText("Transcribed Text", transcribedText)
            clipboard.setPrimaryClip(clip)
            Toast.makeText(this, "Text copied to clipboard", Toast.LENGTH_SHORT).show()
        } else {
            Toast.makeText(this, "No text to copy", Toast.LENGTH_SHORT).show()
        }
    }
    
    private fun clearTranscribedText() {
        binding.tvTranscribedText.text = ""
        binding.layoutTranscription.visibility = View.GONE
        binding.tvStatus.text = if (viewModel.isConfigured()) "Tap microphone to start" else "Configure your AI model in Settings to get started"
        Toast.makeText(this, "Text cleared", Toast.LENGTH_SHORT).show()
    }

    private fun startDictation() {
        // Our own overlay, not whichever voice input app the phone would pick.
        // It asks for the microphone itself if it has to.
        @Suppress("DEPRECATION")
        startActivityForResult(
            Intent(this, VoiceRecognitionActivityModern::class.java),
            VOICE_RECOGNITION_REQUEST_CODE
        )
    }

    companion object {
        private const val VOICE_RECOGNITION_REQUEST_CODE = 1001
    }

    @Deprecated("Deprecated in Java")
    override fun onActivityResult(requestCode: Int, resultCode: Int, data: Intent?) {
        super.onActivityResult(requestCode, resultCode, data)
        
        if (requestCode == VOICE_RECOGNITION_REQUEST_CODE && resultCode == Activity.RESULT_OK) {
            val results = data?.getStringArrayListExtra(android.speech.RecognizerIntent.EXTRA_RESULTS)
            val transcribedText = results?.firstOrNull() ?: data?.getStringExtra("transcribed_text")
            
            if (!transcribedText.isNullOrEmpty()) {
                binding.tvTranscribedText.text = transcribedText
                binding.layoutTranscription.visibility = View.VISIBLE
                binding.tvStatus.text = "Transcription complete. Tap microphone to record again."
            }
        }
    }

    private fun updateConfigDisplay() {
        binding.tvCurrentConfig.text = viewModel.getCurrentModelDisplay()
        if (binding.layoutTranscription.visibility == View.VISIBLE) return
        binding.tvStatus.text = if (viewModel.isConfigured()) "Tap microphone to start" else "Configure your AI model in Settings to get started"
    }

    private fun setupFloatingSwitch() {
        // Settings can change this too, so an old position must not be brought back.
        binding.switchFloatingButton.isSaveEnabled = false
        binding.switchFloatingButton.setOnCheckedChangeListener { _, isChecked ->
            if (isChecked && !FloatingButton.canShow(this)) {
                waitingForPermission = true
                startActivity(FloatingButton.permissionScreen(this))
            } else {
                FloatingButton.setEnabled(this, configManager, isChecked)
            }
        }
    }

    private fun updateFloatingSwitch() {
        // Back from the system screen: finish what the user asked for, if they allowed it.
        if (waitingForPermission) {
            waitingForPermission = false
            FloatingButton.setEnabled(this, configManager, FloatingButton.canShow(this))
        }
        binding.switchFloatingButton.isChecked =
            configManager.getFloatingButtonEnabled() && FloatingButton.canShow(this)
    }
}
