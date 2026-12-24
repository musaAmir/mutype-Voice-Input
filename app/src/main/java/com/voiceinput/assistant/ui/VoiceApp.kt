package com.voiceinput.assistant.ui

import android.Manifest
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.provider.Settings
import android.speech.RecognizerIntent
import androidx.core.content.ContextCompat

/** Which app opens when a keyboard or another app asks for voice input. */
sealed class VoiceApp {
    data object Mutype : VoiceApp()

    /** Android asks each time. */
    data object NotChosen : VoiceApp()
    data class Other(val name: String, val packageName: String) : VoiceApp()

    companion object {
        /** The same question that a keyboard asks. */
        fun question(): Intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH)
            .putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)

        fun current(context: Context): VoiceApp {
            val packages = context.packageManager
            val answer = packages.resolveActivity(question(), PackageManager.MATCH_DEFAULT_ONLY)?.activityInfo
                ?: return NotChosen
            if (answer.packageName == context.packageName) return Mutype
            // With no app chosen, the answer is Android's own list of apps, which can't take voice itself.
            val canListen = packages.queryIntentActivities(question(), PackageManager.MATCH_DEFAULT_ONLY)
                .any { it.activityInfo.packageName == answer.packageName }
            if (!canListen) return NotChosen
            return Other(answer.applicationInfo.loadLabel(packages).toString(), answer.packageName)
        }
    }
}

fun Context.hasMicrophone(): Boolean =
    ContextCompat.checkSelfPermission(this, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED

/** Android's page about an app, with its permissions and what it opens by default. */
fun Context.appPage(packageName: String = this.packageName): Intent =
    Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null))
        .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
