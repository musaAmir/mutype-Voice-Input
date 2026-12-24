package com.voiceinput.assistant

import com.voiceinput.assistant.data.audio.AudioSpec
import com.voiceinput.assistant.data.audio.Microphone
import com.voiceinput.assistant.data.audio.PcmSource
import com.voiceinput.assistant.data.model.VoiceInputConfig
import com.voiceinput.assistant.data.network.Transcriber
import com.voiceinput.assistant.data.repository.ApiKeyStore
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.data.repository.KeyValueStore
import com.voiceinput.assistant.data.repository.SecretBox
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicInteger
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import kotlin.math.PI
import kotlin.math.pow
import kotlin.math.sin

/** A tone at the given level below full scale, as 16-bit PCM. */
fun tone(milliseconds: Int, decibels: Double, offset: Int = 0): ByteArray {
    val samples = AudioSpec.SAMPLE_RATE * milliseconds / 1000
    val peak = 32767 * 10.0.pow(decibels / 20) * 2.0.pow(0.5)
    val pcm = ByteArray(samples * 2)
    for (i in 0 until samples) {
        val value = (peak * sin(2 * PI * 220 * i / AudioSpec.SAMPLE_RATE)).toInt() + offset
        pcm[2 * i] = value.toByte()
        pcm[2 * i + 1] = (value shr 8).toByte()
    }
    return pcm
}

/** Gives audio ten times faster than a real microphone, and counts how many are open. */
class FakeMicrophone(
    private val sound: ByteArray = tone(40, -20.0),
    private val millisecondsPerRead: Long = 4
) : Microphone {
    val open = AtomicInteger()
    val opened = AtomicInteger()

    override fun open(): PcmSource {
        open.incrementAndGet()
        opened.incrementAndGet()
        return object : PcmSource {
            private var closed = false

            override fun start() = Unit

            override fun read(buffer: ByteArray): Int {
                check(!closed) { "Read after close" }
                Thread.sleep(millisecondsPerRead)
                sound.copyInto(buffer, 0, 0, minOf(sound.size, buffer.size))
                check(!closed) { "Closed during a read" }
                return buffer.size
            }

            override fun close() {
                closed = true
                open.decrementAndGet()
            }
        }
    }
}

class FakeTranscriber(private val answer: suspend (Int) -> String = { "hello" }) : Transcriber {
    val sent = CopyOnWriteArrayList<ByteArray>()
    val configs = CopyOnWriteArrayList<VoiceInputConfig>()

    override suspend fun transcribe(wav: ByteArray, config: VoiceInputConfig): String {
        sent += wav
        configs += config
        return answer(sent.size)
    }
}

class MemoryStore(vararg values: Pair<String, Any>) : KeyValueStore {
    val values = mutableMapOf(*values)

    override fun string(key: String) = values[key] as String?
    override fun int(key: String, default: Int) = values[key] as Int? ?: default
    override fun float(key: String, default: Float) = values[key] as Float? ?: default
    override fun boolean(key: String, default: Boolean) = values[key] as Boolean? ?: default
    override fun put(vararg changes: Pair<String, Any?>) {
        for ((key, value) in changes) if (value == null) values.remove(key) else values[key] = value
    }
}

fun newKey(): SecretKey = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()

fun configurationManager(
    prefs: KeyValueStore = MemoryStore(),
    keys: KeyValueStore = MemoryStore(),
    box: SecretBox = newKey().let { key -> SecretBox { key } }
) = ConfigurationManager(prefs, ApiKeyStore(keys, box))

/** Waits for something that happens on another thread. */
fun waitUntil(what: String, condition: () -> Boolean) {
    val deadline = System.nanoTime() + 5_000_000_000
    while (!condition()) {
        if (System.nanoTime() > deadline) throw AssertionError("Never happened: $what")
        Thread.sleep(2)
    }
}
