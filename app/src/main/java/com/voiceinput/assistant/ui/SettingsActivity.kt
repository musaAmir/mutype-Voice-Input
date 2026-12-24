package com.voiceinput.assistant.ui

import android.os.Bundle
import android.view.View
import android.widget.*
import androidx.activity.viewModels
import androidx.appcompat.app.AlertDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.widget.doOnTextChanged
import androidx.lifecycle.lifecycleScope
import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.services.FloatingButton
import com.voiceinput.assistant.viewmodels.SettingsViewModel
import com.voiceinput.assistant.viewmodels.SettingsUiState
import dagger.hilt.android.AndroidEntryPoint
import kotlinx.coroutines.launch
import javax.inject.Inject
import kotlin.math.roundToInt

@AndroidEntryPoint
class SettingsActivity : AppCompatActivity() {

    private val viewModel: SettingsViewModel by viewModels()

    @Inject
    lateinit var configManager: ConfigurationManager

    private lateinit var modelSpinner: Spinner
    private lateinit var languageButton: Button
    private lateinit var apiKeyEditText: EditText
    private lateinit var temperatureSeekBar: SeekBar
    private lateinit var saveButton: Button
    private lateinit var testButton: Button
    private lateinit var floatingToggle: CheckBox
    private var waitingForPermission = false

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        
        // Create clean scrollable layout
        val scrollView = ScrollView(this)
        val layout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 48, 48, 48)
        }
        scrollView.addView(layout)

        // Title
        val title = TextView(this).apply {
            text = "Voice Input Settings"
            textSize = 24f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 48)
            gravity = android.view.Gravity.CENTER
        }
        layout.addView(title)
        
        // Add section divider
        val divider1 = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 
                2
            ).apply { setMargins(0, 0, 0, 32) }
            setBackgroundColor(android.graphics.Color.GRAY)
        }
        layout.addView(divider1)

        // AI Configuration Section
        val aiSectionTitle = TextView(this).apply {
            text = "AI Configuration"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 0, 0, 16)
        }
        layout.addView(aiSectionTitle)
        
        // Model selection
        val modelLabel = TextView(this).apply { 
            text = "AI Model:"
            textSize = 14f
            setPadding(0, 8, 0, 8)
        }
        layout.addView(modelLabel)
        
        modelSpinner = Spinner(this).apply {
            val adapter = ArrayAdapter(
                this@SettingsActivity,
                android.R.layout.simple_spinner_item,
                viewModel.getModelDisplayNames()
            )
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            this.adapter = adapter
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 16) }
        }
        layout.addView(modelSpinner)

        // API Key
        val apiKeyLabel = TextView(this).apply { 
            text = "API Key:"
            textSize = 14f
            setPadding(0, 16, 0, 8)
        }
        layout.addView(apiKeyLabel)
        
        apiKeyEditText = EditText(this).apply {
            // Without the text class, Android shows the key in full.
            inputType = android.text.InputType.TYPE_CLASS_TEXT or
                android.text.InputType.TYPE_TEXT_VARIATION_PASSWORD
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 16) }
            setPadding(16, 16, 16, 16)
        }
        layout.addView(apiKeyEditText)

        // Language
        val languageLabel = TextView(this).apply { 
            text = "Languages you speak:"
            textSize = 14f
            setPadding(0, 24, 0, 8)
        }
        layout.addView(languageLabel)
        
        languageButton = Button(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener { chooseLanguages() }
        }
        layout.addView(languageButton)

        val languageHelp = TextView(this).apply {
            text = "GPT-Transcribe can follow several languages in one recording. " +
                "The other Whisper and GPT models detect the language if you choose more than one. " +
                "Google uses only one."
            textSize = 12f
            setPadding(0, 8, 0, 16)
        }
        layout.addView(languageHelp)

        // Temperature
        val tempLabel = TextView(this).apply { 
            text = "Temperature: 0.3"
            textSize = 14f
            setPadding(0, 24, 0, 8)
        }
        layout.addView(tempLabel)
        
        temperatureSeekBar = SeekBar(this).apply {
            max = 100
            progress = 30
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 32) }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    tempLabel.text = "Temperature: ${progress / 100f}"
                    if (fromUser) viewModel.onTemperatureChanged(progress / 100f)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        layout.addView(temperatureSeekBar)

        // Theme Selection Section
        val themeSectionTitle = TextView(this).apply {
            text = "Appearance"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 16, 0, 16)
        }
        layout.addView(themeSectionTitle)

        // Theme Selection
        val themeLabel = TextView(this).apply { 
            text = "App Theme:"
            textSize = 14f
            setPadding(0, 8, 0, 8)
        }
        layout.addView(themeLabel)
        
        val themeSpinner = Spinner(this).apply {
            val adapter = ArrayAdapter(
                this@SettingsActivity,
                android.R.layout.simple_spinner_item,
                listOf("AMOLED Black", "Dark Gray", "Dark Blue")
            )
            adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item)
            this.adapter = adapter
            
            // Fix theme mapping - get current theme and map correctly
            val currentTheme = configManager.getAppTheme()
            val themeIndex = when (currentTheme) {
                ConfigurationManager.AppTheme.AMOLED_BLACK -> 0
                ConfigurationManager.AppTheme.DARK_GRAY -> 1
                ConfigurationManager.AppTheme.DARK_BLUE -> 2
            }
            setSelection(themeIndex)
            
            onItemSelectedListener = object : android.widget.AdapterView.OnItemSelectedListener {
                override fun onItemSelected(parent: android.widget.AdapterView<*>?, view: android.view.View?, position: Int, id: Long) {
                    val selectedTheme = when (position) {
                        0 -> ConfigurationManager.AppTheme.AMOLED_BLACK
                        1 -> ConfigurationManager.AppTheme.DARK_GRAY
                        2 -> ConfigurationManager.AppTheme.DARK_BLUE
                        else -> ConfigurationManager.AppTheme.AMOLED_BLACK
                    }
                    configManager.setAppTheme(selectedTheme)
                }
                override fun onNothingSelected(parent: android.widget.AdapterView<*>?) {}
            }
            
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 24) }
        }
        layout.addView(themeSpinner)

        // Behavior Section
        val behaviorSectionTitle = TextView(this).apply {
            text = "Recording Behavior"
            textSize = 18f
            setTypeface(null, android.graphics.Typeface.BOLD)
            setPadding(0, 16, 0, 16)
        }
        layout.addView(behaviorSectionTitle)

        // Auto-start Recording Toggle
        val autoStartToggle = CheckBox(this).apply {
            text = "Auto-start recording when overlay opens"
            textSize = 14f
            isChecked = configManager.getAutoStartRecording()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 8, 0, 16) }
            setOnCheckedChangeListener { _, isChecked ->
                configManager.setAutoStartRecording(isChecked)
            }
        }
        layout.addView(autoStartToggle)

        // Transcription Delay
        val delayLabel = TextView(this).apply { 
            text = "Transcription Display Duration: ${configManager.getTranscriptionDelay()}ms"
            textSize = 14f
            setPadding(0, 16, 0, 8)
        }
        layout.addView(delayLabel)
        
        val delaySeekBar = SeekBar(this).apply {
            max = 5000
            progress = configManager.getTranscriptionDelay()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 16) }
            setOnSeekBarChangeListener(object : SeekBar.OnSeekBarChangeListener {
                override fun onProgressChanged(seekBar: SeekBar?, progress: Int, fromUser: Boolean) {
                    delayLabel.text = "Transcription Display Duration: ${progress}ms"
                    configManager.setTranscriptionDelay(progress)
                }
                override fun onStartTrackingTouch(seekBar: SeekBar?) {}
                override fun onStopTrackingTouch(seekBar: SeekBar?) {}
            })
        }
        layout.addView(delaySeekBar)

        // Floating Button Toggle
        floatingToggle = CheckBox(this).apply {
            text = "Enable system-wide floating voice button"
            textSize = 14f
            isChecked = configManager.getFloatingButtonEnabled()
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 16, 0, 24) }
            setOnCheckedChangeListener { _, isChecked ->
                if (isChecked && !FloatingButton.canShow(this@SettingsActivity)) {
                    waitingForPermission = true
                    startActivity(FloatingButton.permissionScreen(this@SettingsActivity))
                } else {
                    FloatingButton.setEnabled(this@SettingsActivity, configManager, isChecked)
                }
            }
        }
        layout.addView(floatingToggle)

        // Add final section divider
        val divider2 = View(this).apply {
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT, 
                2
            ).apply { setMargins(0, 32, 0, 32) }
            setBackgroundColor(android.graphics.Color.GRAY)
        }
        layout.addView(divider2)

        // Buttons - properly aligned
        val buttonLayout = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(0, 16, 0, 32)
        }

        testButton = Button(this).apply {
            text = "Test Connection"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply { setMargins(0, 0, 0, 16) }
            setOnClickListener {
                isEnabled = false
                text = "Testing..."
                lifecycleScope.launch {
                    viewModel.testConnection()
                    text = "Test Connection"
                    isEnabled = viewModel.uiState.value.canTestConnection
                }
            }
        }
        buttonLayout.addView(testButton)

        saveButton = Button(this).apply {
            text = "Save Settings"
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            )
            setOnClickListener {
                lifecycleScope.launch {
                    viewModel.saveSettings()
                }
            }
        }
        buttonLayout.addView(saveButton)

        layout.addView(buttonLayout)
        setContentView(scrollView)

        setupListeners()
        observeViewModel()
    }

    private fun setupListeners() {
        apiKeyEditText.doOnTextChanged { text, _, _, _ ->
            viewModel.updateApiKey(text.toString())
        }
        modelSpinner.onItemSelectedListener = object : AdapterView.OnItemSelectedListener {
            override fun onItemSelected(parent: AdapterView<*>?, view: View?, position: Int, id: Long) {
                viewModel.onModelSelected(position)
            }
            override fun onNothingSelected(parent: AdapterView<*>?) {}
        }
    }

    private fun observeViewModel() {
        lifecycleScope.launch {
            viewModel.uiState.collect { state ->
                updateUI(state)
            }
        }

        lifecycleScope.launch {
            viewModel.events.collect { event ->
                when (event) {
                    is SettingsViewModel.Event.SettingsSaved -> {
                        Toast.makeText(this@SettingsActivity, "Settings saved successfully!", Toast.LENGTH_SHORT).show()
                        finish()
                    }
                    is SettingsViewModel.Event.TestConnectionSuccess ->
                        Toast.makeText(this@SettingsActivity, "It works. Remember to save.", Toast.LENGTH_SHORT).show()
                    is SettingsViewModel.Event.Failed ->
                        Toast.makeText(this@SettingsActivity, event.message, Toast.LENGTH_LONG).show()
                }
            }
        }
    }

    override fun onResume() {
        super.onResume()
        // Back from the system screen: finish what the user asked for, if they allowed it.
        if (waitingForPermission) {
            waitingForPermission = false
            FloatingButton.setEnabled(this, configManager, FloatingButton.canShow(this))
            floatingToggle.isChecked = configManager.getFloatingButtonEnabled()
        }
    }

    private fun chooseLanguages() {
        val chosen = viewModel.uiState.value.languages.toMutableSet()
        AlertDialog.Builder(this)
            .setTitle("Languages you speak")
            .setMultiChoiceItems(
                Languages.all.map { it.displayName }.toTypedArray(),
                Languages.all.map { it.code in chosen }.toBooleanArray()
            ) { _, index, isChecked ->
                val code = Languages.all[index].code
                if (isChecked) chosen.add(code) else chosen.remove(code)
            }
            .setPositiveButton("Done") { _, _ -> viewModel.onLanguagesSelected(chosen.toList()) }
            .setNeutralButton("Auto-detect") { _, _ -> viewModel.onLanguagesSelected(emptyList()) }
            .show()
    }

    private fun updateUI(state: SettingsUiState) {
        modelSpinner.setSelection(viewModel.indexOf(state.model))
        languageButton.text = Languages.describe(state.languages)
        temperatureSeekBar.progress = (state.temperature * 100).roundToInt()
        // GPT-Transcribe has no such setting.
        temperatureSeekBar.isEnabled = state.model != AIModel.GPT_TRANSCRIBE

        apiKeyEditText.hint = "${state.model.apiKeyLabel} (${state.model.apiKeyHint})"
        if (apiKeyEditText.text.toString() != state.apiKey) {
            apiKeyEditText.setText(state.apiKey)
        }

        testButton.isEnabled = state.canTestConnection
    }
}
