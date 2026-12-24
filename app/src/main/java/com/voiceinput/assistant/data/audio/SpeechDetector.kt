package com.voiceinput.assistant.data.audio

import kotlin.math.log10
import kotlin.math.sqrt

/**
 * Tells a recording with nothing in it from one with speech.
 *
 * Speech models make up phrases such as "Thank you" when they get silence, so a silent
 * recording is never sent. The limits are low on purpose: sending a quiet room costs
 * little, but dropping someone's quiet words would lose them.
 */
object SpeechDetector {

    private const val WINDOW_MS = 30
    private const val MIN_LOUD_WINDOWS = 4 // 120 ms, about one short word

    /** Anything this loud counts, however even it is. */
    private const val CLEARLY_AUDIBLE_DB = -50.0

    /** Fainter sound counts when it stands out from the background. */
    private const val FAINTEST_DB = -65.0
    private const val ABOVE_BACKGROUND_DB = 8.0

    private const val QUIET_ROOM_DB = -55.0
    private const val LOUD_VOICE_DB = -14.0

    fun hasSpeech(pcm: ByteArray, sampleRate: Int = AudioSpec.SAMPLE_RATE): Boolean {
        val levels = levels(pcm, sampleRate)
        if (levels.size < MIN_LOUD_WINDOWS) return false

        val background = levels.sorted()[levels.size / 5]
        val limit = minOf(
            CLEARLY_AUDIBLE_DB,
            maxOf(FAINTEST_DB, background + ABOVE_BACKGROUND_DB)
        )
        return levels.count { it > limit } >= MIN_LOUD_WINDOWS
    }

    /** How high a sound wave should be drawn, from 0 for a quiet room to 1 for a loud voice. */
    fun height(pcm: ByteArray, length: Int): Float {
        val loudest = levels(pcm.copyOf(length), AudioSpec.SAMPLE_RATE).maxOrNull() ?: return 0f
        return ((loudest - QUIET_ROOM_DB) / (LOUD_VOICE_DB - QUIET_ROOM_DB)).coerceIn(0.0, 1.0).toFloat()
    }

    /** Loudness of each window, in decibels below full scale. */
    private fun levels(pcm: ByteArray, sampleRate: Int): List<Double> {
        val samplesPerWindow = sampleRate * WINDOW_MS / 1000
        val sampleCount = pcm.size / AudioSpec.BYTES_PER_SAMPLE
        return (0 until sampleCount / samplesPerWindow).map { window ->
            val first = window * samplesPerWindow
            var sum = 0.0
            var sumOfSquares = 0.0
            for (i in first until first + samplesPerWindow) {
                val sample = ((pcm[2 * i + 1].toInt() shl 8) or (pcm[2 * i].toInt() and 0xff)).toDouble()
                sum += sample
                sumOfSquares += sample * sample
            }
            // Some microphones add a constant offset, which isn't sound.
            val mean = sum / samplesPerWindow
            val power = maxOf(0.0, sumOfSquares / samplesPerWindow - mean * mean)
            20 * log10(maxOf(sqrt(power), 0.01) / 32768.0)
        }
    }
}
