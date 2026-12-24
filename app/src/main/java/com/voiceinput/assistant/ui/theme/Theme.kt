package com.voiceinput.assistant.ui.theme

import android.graphics.Color.TRANSPARENT
import android.os.Build
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.isSystemInDarkTheme
import androidx.compose.material3.ColorScheme
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Typography
import androidx.compose.material3.darkColorScheme
import androidx.compose.material3.dynamicDarkColorScheme
import androidx.compose.material3.dynamicLightColorScheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.em
import androidx.compose.ui.unit.sp
import com.voiceinput.assistant.data.repository.AppTheme
import com.voiceinput.assistant.data.repository.Settings

private val Light = lightColorScheme(
    primary = Color(0xFF0B6650),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC3E8DA),
    onPrimaryContainer = Color(0xFF05382B),
    secondary = Color(0xFF4A6259),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFD9E8E0),
    onSecondaryContainer = Color(0xFF1B332A),
    tertiary = Color(0xFF8A4B16),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFFFE0C7),
    onTertiaryContainer = Color(0xFF4B2503),
    background = Color(0xFFF4F7F5),
    onBackground = Color(0xFF14211C),
    surface = Color(0xFFF4F7F5),
    onSurface = Color(0xFF14211C),
    surfaceVariant = Color(0xFFDDE6E1),
    onSurfaceVariant = Color(0xFF47564F),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFBFDFC),
    surfaceContainer = Color(0xFFEAF0ED),
    surfaceContainerHigh = Color(0xFFE3EBE7),
    surfaceContainerHighest = Color(0xFFDCE6E1),
    outline = Color(0xFF6F7F77),
    outlineVariant = Color(0xFFC2CFC8)
)

private val Dark = darkColorScheme(
    primary = Color(0xFF86D6BC),
    onPrimary = Color(0xFF00382A),
    primaryContainer = Color(0xFF13503F),
    onPrimaryContainer = Color(0xFFC3E8DA),
    secondary = Color(0xFFB2CCC0),
    onSecondary = Color(0xFF1E352C),
    secondaryContainer = Color(0xFF2C4239),
    onSecondaryContainer = Color(0xFFD5E8DE),
    tertiary = Color(0xFFFFB985),
    onTertiary = Color(0xFF4B2503),
    tertiaryContainer = Color(0xFF5E3410),
    onTertiaryContainer = Color(0xFFFFE0C7),
    background = Color(0xFF0F1513),
    onBackground = Color(0xFFE1E9E5),
    surface = Color(0xFF0F1513),
    onSurface = Color(0xFFE1E9E5),
    surfaceVariant = Color(0xFF3B4842),
    onSurfaceVariant = Color(0xFFB4C2BB),
    surfaceContainerLowest = Color(0xFF0A0F0D),
    surfaceContainerLow = Color(0xFF161D1A),
    surfaceContainer = Color(0xFF1B2320),
    surfaceContainerHigh = Color(0xFF242D29),
    surfaceContainerHighest = Color(0xFF2F3834),
    outline = Color(0xFF85948C),
    outlineVariant = Color(0xFF3B4842)
)

/** Pixels that are fully black are off on an OLED screen. */
private fun ColorScheme.black() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0E1110),
    surfaceContainer = Color(0xFF131716)
)

// The phone's own typeface, so that the font someone has chosen for their phone is respected.
private val Type = Typography().run {
    fun TextStyle.tight(weight: FontWeight, spacing: Float = -0.02f) = copy(fontWeight = weight, letterSpacing = spacing.em)
    copy(
        displaySmall = displaySmall.tight(FontWeight.Bold, -0.03f).copy(fontSize = 38.sp, lineHeight = 42.sp),
        headlineMedium = headlineMedium.tight(FontWeight.Bold),
        headlineSmall = headlineSmall.tight(FontWeight.Bold),
        titleLarge = titleLarge.tight(FontWeight.SemiBold, -0.01f),
        titleMedium = titleMedium.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp),
        bodyLarge = bodyLarge.copy(letterSpacing = 0.sp),
        bodyMedium = bodyMedium.copy(letterSpacing = 0.sp),
        labelLarge = labelLarge.copy(fontWeight = FontWeight.SemiBold, letterSpacing = 0.sp)
    )
}

@Composable
fun MutypeTheme(settings: Settings, content: @Composable () -> Unit) {
    val dark = when (settings.theme) {
        AppTheme.SYSTEM -> isSystemInDarkTheme()
        AppTheme.LIGHT -> false
        AppTheme.DARK, AppTheme.BLACK -> true
    }
    val context = LocalContext.current
    val phoneColors = settings.phoneColors && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors = when {
        phoneColors && dark -> dynamicDarkColorScheme(context)
        phoneColors -> dynamicLightColorScheme(context)
        dark -> Dark
        else -> Light
    }

    // The clock and the battery have to be readable when the app isn't in the same mode as the phone.
    val activity = LocalActivity.current as? ComponentActivity
    DisposableEffect(activity, dark) {
        val style = SystemBarStyle.auto(TRANSPARENT, TRANSPARENT) { dark }
        activity?.enableEdgeToEdge(style, style)
        onDispose {}
    }

    MaterialTheme(
        colorScheme = if (settings.theme == AppTheme.BLACK) colors.black() else colors,
        typography = Type,
        content = content
    )
}
