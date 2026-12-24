package com.voiceinput.assistant.services

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.os.Bundle
import android.provider.Settings
import android.text.InputType
import kotlin.math.roundToInt

/** The button that shows while the keyboard is open. Only the user can turn it on, in Android's settings. */
object KeyboardButton {

    private fun service(context: Context) = ComponentName(context, KeyboardButtonService::class.java)

    fun isOn(context: Context): Boolean =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.ENABLED_ACCESSIBILITY_SERVICES)
            .orEmpty().split(':').any { ComponentName.unflattenFromString(it) == service(context) }

    /** Android's list of accessibility services. Many phones scroll to mutype and light it up. */
    fun settingsScreen(context: Context): Intent {
        val name = service(context).flattenToString()
        return Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS)
            .putExtra(":settings:fragment_args_key", name)
            .putExtra(":settings:show_fragment_args", Bundle().apply { putString(":settings:fragment_args_key", name) })
    }

    /** Whether a field with this [inputType] is for a password or a code. */
    fun isPassword(inputType: Int): Boolean {
        val variation = inputType and InputType.TYPE_MASK_VARIATION
        return when (inputType and InputType.TYPE_MASK_CLASS) {
            InputType.TYPE_CLASS_TEXT -> variation == InputType.TYPE_TEXT_VARIATION_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_WEB_PASSWORD ||
                variation == InputType.TYPE_TEXT_VARIATION_VISIBLE_PASSWORD
            InputType.TYPE_CLASS_NUMBER -> variation == InputType.TYPE_NUMBER_VARIATION_PASSWORD
            else -> false
        }
    }

    /** [text] with the spaces it needs between the characters on each side of the cursor. */
    fun spaced(before: Char?, text: String, after: Char?): String {
        val start = if (before == null || before.isWhitespace() || before in "([{\"'“‘«¿¡/@#-") "" else " "
        val end = if (after != null && after.isLetterOrDigit()) " " else ""
        return start + text + end
    }
}

/**
 * Where the button is, in dp from the right edge of the screen and from the top of the keyboard.
 * That way it follows keyboards of different heights, and can be dragged on top of the keyboard too.
 */
data class ButtonSpot(val fromRight: Int, val aboveKeyboard: Int) {

    /** The screen and the button, in pixels. */
    data class Area(val width: Int, val height: Int, val keyboardTop: Int, val button: Int, val density: Float) {
        /** The nearest corner that keeps the whole button on the screen. */
        fun keepInside(x: Int, y: Int): Pair<Int, Int> =
            x.coerceIn(0, maxOf(0, width - button)) to y.coerceIn(0, maxOf(0, height - button))
    }

    /** The top left corner of the button in pixels. */
    fun corner(area: Area): Pair<Int, Int> = area.keepInside(
        area.width - area.button - (fromRight * area.density).roundToInt(),
        area.keyboardTop - area.button - (aboveKeyboard * area.density).roundToInt()
    )

    companion object {
        /** Above the row next to the keyboard, where chat apps have their own Send button. */
        val DEFAULT = ButtonSpot(fromRight = 12, aboveKeyboard = 72)

        fun at(x: Int, y: Int, area: Area) = ButtonSpot(
            ((area.width - area.button - x) / area.density).roundToInt(),
            ((area.keyboardTop - area.button - y) / area.density).roundToInt()
        )
    }
}
