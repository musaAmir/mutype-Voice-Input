package com.voiceinput.assistant

import android.app.Application
import android.content.Context
import android.os.Handler
import android.os.Looper
import com.voiceinput.assistant.services.FloatingButton

class VoiceInputApplication : Application() {

    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        deleteOldRecordings()

        // Show the floating button again if it was on. A small delay lets the app finish starting.
        Handler(Looper.getMainLooper()).postDelayed({ FloatingButton.restore(this, container.configuration) }, 1000)
    }

    /** Version 1.1 and older left the recording behind when a transcription failed. */
    private fun deleteOldRecordings() {
        val old = cacheDir.listFiles { file -> file.name.startsWith("audio_") && file.name.endsWith(".wav") }
        old?.forEach { it.delete() }
    }
}

val Context.container: AppContainer
    get() = (applicationContext as VoiceInputApplication).container
