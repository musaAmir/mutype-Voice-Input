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
import com.voiceinput.assistant.data.repository.AppColor
import com.voiceinput.assistant.data.repository.AppTheme
import com.voiceinput.assistant.data.repository.Settings

// Gray without a tint, and one color: the mint of the app icon, or the orange of the microphone in it.
private val Light = lightColorScheme(
    primary = Color(0xFF0B6650),
    onPrimary = Color.White,
    primaryContainer = Color(0xFFC3E8DA),
    onPrimaryContainer = Color(0xFF05382B),
    secondary = Color(0xFF5C5C60),
    onSecondary = Color.White,
    secondaryContainer = Color(0xFFE4E4E6),
    onSecondaryContainer = Color(0xFF1C1C1F),
    tertiary = Color(0xFF5C5C60),
    onTertiary = Color.White,
    tertiaryContainer = Color(0xFFE4E4E6),
    onTertiaryContainer = Color(0xFF1C1C1F),
    background = Color(0xFFF6F6F7),
    onBackground = Color(0xFF17171A),
    surface = Color(0xFFF6F6F7),
    onSurface = Color(0xFF17171A),
    surfaceVariant = Color(0xFFE2E2E5),
    onSurfaceVariant = Color(0xFF55555B),
    surfaceContainerLowest = Color.White,
    surfaceContainerLow = Color(0xFFFDFDFD),
    surfaceContainer = Color(0xFFEDEDEF),
    surfaceContainerHigh = Color(0xFFE7E7E9),
    surfaceContainerHighest = Color(0xFFDFDFE2),
    outline = Color(0xFF77777D),
    outlineVariant = Color(0xFFCBCBD0)
)

private val Dark = darkColorScheme(
    primary = Color(0xFF8FE3BE),
    onPrimary = Color(0xFF05281C),
    primaryContainer = Color(0xFF14322A),
    onPrimaryContainer = Color(0xFFC4F2DD),
    secondary = Color(0xFFC6C6CB),
    onSecondary = Color(0xFF1C1C1F),
    secondaryContainer = Color(0xFF2B2B30),
    onSecondaryContainer = Color(0xFFF1F1F3),
    tertiary = Color(0xFFC6C6CB),
    onTertiary = Color(0xFF1C1C1F),
    tertiaryContainer = Color(0xFF232327),
    onTertiaryContainer = Color(0xFFF1F1F3),
    background = Color(0xFF0B0B0D),
    onBackground = Color(0xFFF1F1F3),
    surface = Color(0xFF0B0B0D),
    onSurface = Color(0xFFF1F1F3),
    surfaceVariant = Color(0xFF2B2B30),
    onSurfaceVariant = Color(0xFFA9A9B0),
    surfaceContainerLowest = Color(0xFF070708),
    surfaceContainerLow = Color(0xFF151517),
    surfaceContainer = Color(0xFF1A1A1D),
    surfaceContainerHigh = Color(0xFF212125),
    surfaceContainerHighest = Color(0xFF2B2B30),
    outline = Color(0xFF7C7C84),
    outlineVariant = Color(0xFF35353B)
)

private val LightOrange = Light.copy(
    primary = Color(0xFFB03A12),
    primaryContainer = Color(0xFFFFDDD0),
    onPrimaryContainer = Color(0xFF5A1C06)
)

private val DarkOrange = Dark.copy(
    primary = Color(0xFFFF8359),
    onPrimary = Color(0xFF2B0B00),
    primaryContainer = Color(0xFF3B1D12),
    onPrimaryContainer = Color(0xFFFFD0BF)
)

/** Pixels that are fully black are off on an OLED screen. */
private fun ColorScheme.black() = copy(
    background = Color.Black,
    surface = Color.Black,
    surfaceContainerLowest = Color.Black,
    surfaceContainerLow = Color(0xFF0D0D0E),
    surfaceContainer = Color(0xFF121214)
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
    val phoneColors = settings.color == AppColor.PHONE && Build.VERSION.SDK_INT >= Build.VERSION_CODES.S
    val colors = when {
        phoneColors && dark -> dynamicDarkColorScheme(context)
        phoneColors -> dynamicLightColorScheme(context)
        settings.color == AppColor.ORANGE -> if (dark) DarkOrange else LightOrange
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
