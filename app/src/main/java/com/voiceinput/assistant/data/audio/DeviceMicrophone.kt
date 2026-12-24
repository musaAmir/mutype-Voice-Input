package com.voiceinput.assistant.data.audio

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.pm.PackageManager
import android.media.AudioFormat
import android.media.AudioRecord
import android.media.MediaRecorder
import androidx.core.content.ContextCompat
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import kotlin.math.max

@Singleton
class DeviceMicrophone @Inject constructor(
    @ApplicationContext private val context: Context
) : Microphone {

    @SuppressLint("MissingPermission") // Checked first.
    override fun open(): PcmSource {
        val permission = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO)
        if (permission != PackageManager.PERMISSION_GRANTED) {
            throw MicrophoneException("Microphone access is off.\nAllow it in Android settings.")
        }

        val smallest = AudioRecord.getMinBufferSize(AudioSpec.SAMPLE_RATE, CHANNEL, ENCODING)
        val recorder = AudioRecord(
            MediaRecorder.AudioSource.MIC,
            AudioSpec.SAMPLE_RATE,
            CHANNEL,
            ENCODING,
            // Room for half a second, so that a slow moment doesn't lose sound.
            max(smallest * 2, AudioSpec.SAMPLE_RATE)
        )
        if (recorder.state != AudioRecord.STATE_INITIALIZED) {
            recorder.release()
            throw MicrophoneException("The microphone could not be opened.")
        }
        return DeviceSource(recorder)
    }

    private class DeviceSource(private val recorder: AudioRecord) : PcmSource {

        override fun start() {
            recorder.startRecording()
            if (recorder.recordingState != AudioRecord.RECORDSTATE_RECORDING) {
                throw MicrophoneException("Another app is using the microphone.")
            }
        }

        override fun read(buffer: ByteArray): Int = recorder.read(buffer, 0, buffer.size)

        override fun close() {
            try {
                if (recorder.recordingState == AudioRecord.RECORDSTATE_RECORDING) recorder.stop()
            } finally {
                recorder.release()
            }
        }
    }

    private companion object {
        const val CHANNEL = AudioFormat.CHANNEL_IN_MONO
        const val ENCODING = AudioFormat.ENCODING_PCM_16BIT
    }
}
