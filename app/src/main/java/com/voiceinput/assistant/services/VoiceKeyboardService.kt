package com.voiceinput.assistant.services

import android.content.Context
import android.inputmethodservice.InputMethodService
import android.os.Build
import android.os.SystemClock
import android.text.InputType
import android.view.KeyEvent
import android.view.View
import android.view.inputmethod.EditorInfo
import android.view.inputmethod.InputMethodManager
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.platform.ComposeView
import androidx.core.view.WindowCompat
import androidx.lifecycle.Lifecycle
import androidx.lifecycle.LifecycleRegistry
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.setViewTreeLifecycleOwner
import androidx.savedstate.SavedStateRegistry
import androidx.savedstate.SavedStateRegistryController
import androidx.savedstate.SavedStateRegistryOwner
import androidx.savedstate.setViewTreeSavedStateRegistryOwner
import com.voiceinput.assistant.container
import com.voiceinput.assistant.data.model.Fix
import com.voiceinput.assistant.data.model.TranscriptionResult
import com.voiceinput.assistant.data.repository.VoiceSession
import com.voiceinput.assistant.ui.MainActivity
import com.voiceinput.assistant.ui.appPage
import com.voiceinput.assistant.ui.components.copy
import com.voiceinput.assistant.ui.components.open
import com.voiceinput.assistant.ui.overlay.KeyboardPanel
import com.voiceinput.assistant.ui.theme.MutypeTheme
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch

/**
 * A keyboard with a microphone instead of keys. It listens when someone switches to it, writes the
 * text where the cursor is, and gives the place back to the keyboard that was there before.
 */
class VoiceKeyboardService : InputMethodService(), SavedStateRegistryOwner {

    private val lifecycleRegistry = LifecycleRegistry(this)
    private val savedState = SavedStateRegistryController.create(this)
    override val lifecycle: Lifecycle get() = lifecycleRegistry
    override val savedStateRegistry: SavedStateRegistry get() = savedState.savedStateRegistry

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
    private val memory by lazy { getSharedPreferences("voice_keyboard", Context.MODE_PRIVATE) }

    private var session by mutableStateOf<VoiceSession?>(null)
    private var choosingLanguage by mutableStateOf(false)
    private var password by mutableStateOf(false)
    private var lostField by mutableStateOf(false)

    private var createdAt = 0L
    private var cameBack = false
    private var delivery: Job? = null
    private var leaving: Job? = null

    /** Counts the fields that have been in use, so that a text doesn't end up in another one. A web page may count as one. */
    private var field = 0
    private var sessionField = 0

    override fun onCreate() {
        super.onCreate()
        savedState.performRestore(null)
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        createdAt = SystemClock.elapsedRealtime()
    }

    override fun onCreateInputView(): View {
        window.window?.decorView?.let {
            it.setViewTreeLifecycleOwner(this)
            it.setViewTreeSavedStateRegistryOwner(this)
        }
        return ComposeView(this).apply {
            // Nobody touches the screen while talking, so keep it from turning off.
            keepScreenOn = true
            setContent {
                val settings by container.configuration.settings.collectAsStateWithLifecycle()
                MutypeTheme(settings) {
                    val color = MaterialTheme.colorScheme.surfaceContainerLow
                    SideEffect { colorBelow(color) }
                    KeyboardPanel(
                        session = session,
                        password = password,
                        lostField = lostField,
                        settings = settings,
                        choosingLanguage = choosingLanguage,
                        onChooseLanguage = { choosingLanguage = it },
                        onLanguages = {
                            container.configuration.setLanguages(it)
                            session?.setLanguages(it)
                        },
                        onStart = ::start,
                        onDone = { session?.stop() },
                        onRetry = { session?.retry() },
                        onFix = ::fix,
                        onCancel = ::giveUp
                    )
                }
            }
        }
    }

    /** The strip with the switch icon is part of the keyboard. From Android 15 on, the panel is drawn behind it. */
    private fun colorBelow(color: Color) {
        val window = window.window ?: return
        @Suppress("DEPRECATION")
        window.navigationBarColor = color.toArgb()
        WindowCompat.getInsetsController(window, window.decorView).isAppearanceLightNavigationBars = color.luminance() > 0.5f
    }

    /** Fullscreen would hide the app behind a copy of its text field. */
    override fun onEvaluateFullscreenMode() = false

    /** Also with a physical keyboard, which can't be spoken to. */
    override fun onEvaluateInputViewShown(): Boolean {
        super.onEvaluateInputViewShown()
        return true
    }

    override fun onStartInput(attribute: EditorInfo?, restarting: Boolean) {
        super.onStartInput(attribute, restarting)
        if (!restarting) field++
        password = TextField.isPassword(attribute?.inputType ?: 0)
        lostField = cameBack && attribute?.inputType == InputType.TYPE_NULL
    }

    override fun onWindowShown() {
        super.onWindowShown()
        lifecycleRegistry.currentState = Lifecycle.State.RESUMED
        leaving?.cancel()
        // The memory outlives the service, which Android may restart while this is the phone's keyboard.
        val byItself = VoiceKeyboard.startsByItself(memory.getBoolean(SHOWN, false), SystemClock.elapsedRealtime() - createdAt)
        memory.edit().putBoolean(SHOWN, true).apply()
        if (byItself && session == null && !password) start()
    }

    override fun onWindowHidden() {
        super.onWindowHidden()
        lifecycleRegistry.currentState = Lifecycle.State.CREATED
        // Web pages may let go of their field when Android's list of keyboards closes. Nobody meant to stop then.
        val justStarted = session != null && SystemClock.elapsedRealtime() - createdAt < 1_000
        if (justStarted && !cameBack && Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            cameBack = true
            requestShowSelf(0)
        }
        // It is hidden for a moment when the screen is turned too.
        leaving = scope.launch {
            delay(700)
            finishElsewhere()
            switchBack()
        }
    }

    override fun onDestroy() {
        finishElsewhere()
        memory.edit().putBoolean(SHOWN, false).apply()
        lifecycleRegistry.currentState = Lifecycle.State.DESTROYED
        scope.cancel()
        super.onDestroy()
    }

    /** Taken here, so that the app doesn't get it too. */
    override fun onKeyDown(keyCode: Int, event: KeyEvent?): Boolean =
        keyCode == KeyEvent.KEYCODE_BACK && isInputViewShown || super.onKeyDown(keyCode, event)

    override fun onKeyUp(keyCode: Int, event: KeyEvent?): Boolean {
        if (keyCode != KeyEvent.KEYCODE_BACK || !isInputViewShown) return super.onKeyUp(keyCode, event)
        if (choosingLanguage) {
            choosingLanguage = false
        } else {
            // Android gives the key to the app if this keyboard is gone before it has answered.
            scope.launch {
                delay(50)
                giveUp()
            }
        }
        return true
    }

    private fun start() {
        val started = container.dictations.startSession()
        session = started
        sessionField = field
        delivery?.cancel()
        delivery = scope.launch {
            val text = started.text()
            session = null
            if (!write(text)) copy(text, COPIED)
            leave()
        }
    }

    /** Writes [text] where the cursor is. Not if the user has moved on to another field. */
    private fun write(text: String): Boolean {
        val input = currentInputConnection
        if (input == null || field != sessionField || password) return false
        val before = input.getTextBeforeCursor(1, 0)?.lastOrNull()
        val after = input.getTextAfterCursor(1, 0)?.firstOrNull()
        val spaced = TextField.spaced(before, text, after)
        input.commitText(spaced, 1)
        // Reading it back also waits for the app to take the text, before the keyboard is replaced.
        return TextField.arrived(spaced, input.getTextBeforeCursor(TextField.ENDING, 0))
    }

    /** The keyboard is gone, but what was said is still transcribed and can be pasted. */
    private fun finishElsewhere() {
        val unfinished = session ?: return
        session = null
        delivery?.cancel()
        unfinished.stop()
        val app = applicationContext
        afterwards.launch { app.copy(unfinished.text(), COPIED) }
    }

    private fun fix(fix: Fix) {
        open(
            when (fix) {
                Fix.PROVIDER_SETTINGS -> MainActivity.openProvider(this)
                Fix.MICROPHONE_PERMISSION -> appPage()
            }
        )
        giveUp()
    }

    private fun giveUp() {
        delivery?.cancel()
        session?.cancel()
        session = null
        leave()
    }

    private fun leave() {
        // Without an earlier keyboard to go back to, the user has to pick one.
        if (!switchBack()) VoiceKeyboard.choose(this)
    }

    private fun switchBack(): Boolean {
        choosingLanguage = false
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) return switchToPreviousInputMethod()
        val token = window.window?.attributes?.token ?: return false
        @Suppress("DEPRECATION") // The replacement needs Android 9.
        return (getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager).switchToLastInputMethod(token)
    }

    private companion object {
        const val SHOWN = "shown"
        const val COPIED = "Copied. Paste it where you want it."

        /** Outlives the keyboard, which Android closes as soon as another one takes over. */
        val afterwards = CoroutineScope(SupervisorJob() + Dispatchers.Main)

        /** Waits for the words. After an error or silence, the user may still try again. */
        suspend fun VoiceSession.text(): String =
            (state.first { it is TranscriptionResult.Success && it.text.isNotEmpty() } as TranscriptionResult.Success).text
    }
}
