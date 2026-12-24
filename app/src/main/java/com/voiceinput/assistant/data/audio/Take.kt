package com.voiceinput.assistant.data.audio

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.isActive
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream
import java.io.IOException
import kotlin.math.min

object AudioSpec {
    const val SAMPLE_RATE = 16_000
    const val BYTES_PER_SAMPLE = 2

    fun bytesFor(seconds: Int): Int = seconds * SAMPLE_RATE * BYTES_PER_SAMPLE
}

/** A microphone that has been opened for one recording. */
interface PcmSource {
    fun start()

    /** Waits for audio and returns the number of bytes read, or 0 or less if there is no more. */
    fun read(buffer: ByteArray): Int

    fun close()
}

/** Opens the microphone. Throws [MicrophoneException] when it can't be used. */
fun interface Microphone {
    fun open(): PcmSource
}

class MicrophoneException(
    message: String,
    /** Whether the user has to allow the microphone first. */
    val needsPermission: Boolean = false
) : IOException(message)

/**
 * One recording, from start to stop.
 *
 * Only the coroutine that runs [record] touches the microphone, so it is always closed,
 * whichever way the recording ends: [finish], the length limit, an error or cancellation.
 * [finish] can be called at any time, also before [record] has got going.
 */
class Take(
    private val microphone: Microphone,
    private val maxBytes: Int,
    /** Called for every 40 ms of sound, with the sound and how much there is so far. */
    private val onSound: (chunk: ByteArray, length: Int, total: Int) -> Unit = { _, _, _ -> }
) {
    @Volatile
    private var finishRequested = false

    /** Ends the recording and keeps the audio. */
    fun finish() {
        finishRequested = true
    }

    /** Records until [finish] or the length limit, and returns the raw PCM. */
    suspend fun record(): ByteArray = withContext(Dispatchers.IO) {
        val audio = ByteArrayOutputStream()
        if (finishRequested) return@withContext audio.toByteArray()

        val source = microphone.open()
        try {
            source.start()
            val buffer = ByteArray(READ_SIZE)
            while (isActive && !finishRequested && audio.size() < maxBytes) {
                val count = source.read(buffer)
                if (count <= 0) {
                    // The microphone was taken away. Keep what was said up to then.
                    if (audio.size() == 0) throw MicrophoneException("The microphone gave no sound.")
                    break
                }
                audio.write(buffer, 0, min(count, maxBytes - audio.size()))
                onSound(buffer, count, audio.size())
            }
        } finally {
            source.close()
        }
        ensureActive()
        audio.toByteArray()
    }

    private companion object {
        /** 40 ms, so that stopping feels immediate. */
        const val READ_SIZE = AudioSpec.SAMPLE_RATE * AudioSpec.BYTES_PER_SAMPLE / 25
    }
}
