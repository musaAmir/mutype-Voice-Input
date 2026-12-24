package com.voiceinput.assistant.ui

import android.content.Context
import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.navigation.NavHostController
import androidx.navigation.compose.NavHost
import androidx.navigation.compose.composable
import androidx.navigation.compose.rememberNavController
import com.voiceinput.assistant.container
import com.voiceinput.assistant.ui.guide.GuideScreen
import com.voiceinput.assistant.ui.history.HistoryScreen
import com.voiceinput.assistant.ui.home.HomeScreen
import com.voiceinput.assistant.ui.settings.AboutScreen
import com.voiceinput.assistant.ui.settings.AppearanceScreen
import com.voiceinput.assistant.ui.settings.KeyboardButtonScreen
import com.voiceinput.assistant.ui.settings.LanguagesScreen
import com.voiceinput.assistant.ui.settings.ProviderScreen
import com.voiceinput.assistant.ui.settings.SettingsScreen
import com.voiceinput.assistant.ui.settings.VocabularyScreen
import com.voiceinput.assistant.ui.settings.VoiceKeyboardScreen
import com.voiceinput.assistant.ui.theme.MutypeTheme

object Routes {
    const val GUIDE = "guide"
    const val HOME = "home"
    const val HISTORY = "history"
    const val SETTINGS = "settings"
    const val PROVIDER = "provider"
    const val LANGUAGES = "languages"
    const val VOCABULARY = "vocabulary"
    const val VOICE_KEYBOARD = "voice_keyboard"
    const val KEYBOARD_BUTTON = "keyboard_button"
    const val APPEARANCE = "appearance"
    const val ABOUT = "about"
}

class MainActivity : ComponentActivity() {

    /** The screen that the overlay asked for, until it has been opened. */
    private var requested by mutableStateOf<String?>(null)

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        if (savedInstanceState == null) requested = intent.getStringExtra(EXTRA_SCREEN)

        val container = container
        setContent {
            val settings by container.configuration.settings.collectAsStateWithLifecycle()
            val history by container.history.entries.collectAsStateWithLifecycle()
            val config = container.configuration
            MutypeTheme(settings) {
                Surface(Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.background) {
                    val nav = rememberNavController()
                    val start = remember { if (settings.guideDone) Routes.HOME else Routes.GUIDE }
                    val back: () -> Unit = { nav.back() }

                    NavHost(nav, startDestination = start) {
                        composable(Routes.GUIDE) {
                            GuideScreen(container, settings, nav::open) {
                                config.setGuideDone()
                                nav.navigate(Routes.HOME) { popUpTo(nav.graph.id) { inclusive = true } }
                            }
                        }
                        composable(Routes.HOME) { HomeScreen(settings, history, nav::open) }
                        composable(Routes.HISTORY) { HistoryScreen(container.history, history, settings, back) }
                        composable(Routes.SETTINGS) { SettingsScreen(config, settings, nav::open, back) }
                        composable(Routes.PROVIDER) { ProviderScreen(container, settings, back) }
                        composable(Routes.LANGUAGES) { LanguagesScreen(config, settings, back) }
                        composable(Routes.VOCABULARY) { VocabularyScreen(config, settings, back) }
                        composable(Routes.VOICE_KEYBOARD) { VoiceKeyboardScreen(config, back) }
                        composable(Routes.KEYBOARD_BUTTON) { KeyboardButtonScreen(config, back) }
                        composable(Routes.APPEARANCE) { AppearanceScreen(config, settings, back) }
                        composable(Routes.ABOUT) { AboutScreen(back) }
                    }

                    LaunchedEffect(requested) {
                        // In the guide, the provider is one of the steps anyway.
                        requested?.let { if (settings.guideDone) nav.open(it) }
                        requested = null
                    }
                }
            }
        }
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        requested = intent.getStringExtra(EXTRA_SCREEN)
    }

    companion object {
        private const val EXTRA_SCREEN = "screen"

        fun openProvider(context: Context): Intent = Intent(context, MainActivity::class.java)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_CLEAR_TOP or Intent.FLAG_ACTIVITY_SINGLE_TOP)
            .putExtra(EXTRA_SCREEN, Routes.PROVIDER)
    }
}

private fun NavHostController.open(route: String) = navigate(route) { launchSingleTop = true }

/** A second tap on "Back" during the animation would otherwise leave an empty screen. */
private fun NavHostController.back() {
    if (previousBackStackEntry != null) popBackStack()
}
