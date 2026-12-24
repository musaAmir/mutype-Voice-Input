package com.voiceinput.assistant.data.audio

import java.nio.ByteBuffer
import java.nio.ByteOrder

/** Puts a WAV header in front of 16-bit mono PCM, the format every provider here accepts. */
object WavEncoder {

    const val HEADER_SIZE = 44

    fun encode(pcm: ByteArray, sampleRate: Int = AudioSpec.SAMPLE_RATE): ByteArray {
        val bytesPerSample = AudioSpec.BYTES_PER_SAMPLE
        return ByteBuffer.allocate(HEADER_SIZE + pcm.size)
            .order(ByteOrder.LITTLE_ENDIAN)
            .put("RIFF".toByteArray(Charsets.US_ASCII))
            .putInt(HEADER_SIZE - 8 + pcm.size)
            .put("WAVEfmt ".toByteArray(Charsets.US_ASCII))
            .putInt(16) // Size of the format block
            .putShort(1) // PCM
            .putShort(1) // Mono
            .putInt(sampleRate)
            .putInt(sampleRate * bytesPerSample) // Bytes per second
            .putShort(bytesPerSample.toShort())
            .putShort((bytesPerSample * 8).toShort())
            .put("data".toByteArray(Charsets.US_ASCII))
            .putInt(pcm.size)
            .put(pcm)
            .array()
    }
}
