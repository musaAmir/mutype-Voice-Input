package com.voiceinput.assistant.services

import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.provider.Settings
import android.view.inputmethod.InputMethodManager

/** The keyboard without keys. Only the user can turn it on and switch to it. */
object VoiceKeyboard {

    private fun manager(context: Context) = context.getSystemService(Context.INPUT_METHOD_SERVICE) as InputMethodManager

    /** Whether it can be chosen when a keyboard is open. */
    fun isOn(context: Context): Boolean =
        manager(context).enabledInputMethodList.any { it.packageName == context.packageName }

    /** Whether it is the keyboard in use right now. */
    fun isInUse(context: Context): Boolean =
        Settings.Secure.getString(context.contentResolver, Settings.Secure.DEFAULT_INPUT_METHOD)
            ?.let(ComponentName::unflattenFromString) == ComponentName(context, VoiceKeyboardService::class.java)

    fun settingsScreen(): Intent = Intent(Settings.ACTION_INPUT_METHOD_SETTINGS)

    /** Android's own list of the keyboards that are turned on. */
    fun choose(context: Context) = manager(context).showInputMethodPicker()

    /**
     * Whether to listen without a tap. Only when someone has just switched to it: if it stays the
     * phone's keyboard for some reason, it must not record each time a text field is opened.
     */
    fun startsByItself(shownBefore: Boolean, millisSinceSwitch: Long): Boolean =
        !shownBefore && millisSinceSwitch < 10_000
}
