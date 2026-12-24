package com.voiceinput.assistant

import android.app.Application
import android.content.Context

class VoiceInputApplication : Application() {

    val container by lazy { AppContainer(this) }

    override fun onCreate() {
        super.onCreate()
        deleteOldRecordings()
    }

    /** Version 1.1 and older left the recording behind when a transcription failed. */
    private fun deleteOldRecordings() {
        val old = cacheDir.listFiles { file -> file.name.startsWith("audio_") && file.name.endsWith(".wav") }
        old?.forEach { it.delete() }
    }
}

val Context.container: AppContainer
    get() = (applicationContext as VoiceInputApplication).container
