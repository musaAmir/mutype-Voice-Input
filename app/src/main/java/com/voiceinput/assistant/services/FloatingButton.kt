package com.voiceinput.assistant.services

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.Settings
import com.voiceinput.assistant.data.repository.ConfigurationManager

/** Turns the floating button on and off. */
object FloatingButton {

    fun canShow(context: Context): Boolean = Settings.canDrawOverlays(context)

    /** The system screen where the user allows the button to show on top of other apps. */
    fun permissionScreen(context: Context): Intent =
        Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:${context.packageName}"))

    /** Saves the choice and shows or removes the button right away. */
    fun setEnabled(context: Context, config: ConfigurationManager, enabled: Boolean) {
        config.setFloatingButtonEnabled(enabled)
        val service = Intent(context, FloatingVoiceService::class.java)
        if (enabled) context.startService(service) else context.stopService(service)
    }

    /** Shows the button if it was on when the app last ran. */
    fun restore(context: Context, config: ConfigurationManager) {
        if (!config.getFloatingButtonEnabled() || !canShow(context)) return
        try {
            context.startService(Intent(context, FloatingVoiceService::class.java))
        } catch (e: IllegalStateException) {
            // Android doesn't let an app that is in the background start this. It shows next time.
        }
    }
}
