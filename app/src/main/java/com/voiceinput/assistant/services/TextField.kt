package com.voiceinput.assistant.services

import android.text.InputType

/** What has to be known about a field in another app before writing in it. */
object TextField {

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

    /** How many characters before the cursor are enough to see that a text has arrived. */
    const val ENDING = 10

    /** Whether [sent] is what the field has [beforeCursor]. Web pages can lose the field and still say yes to a text. */
    fun arrived(sent: String, beforeCursor: CharSequence?): Boolean =
        beforeCursor != null && beforeCursor.endsWith(sent.takeLast(ENDING))
}
