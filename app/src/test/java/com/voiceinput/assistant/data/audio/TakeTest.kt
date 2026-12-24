package com.voiceinput.assistant.data.audio

import com.voiceinput.assistant.FakeMicrophone
import com.voiceinput.assistant.waitUntil
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test

class TakeTest {

    private val microphone = FakeMicrophone()

    @Test
    fun `finish keeps the audio and closes the microphone`() = runBlocking {
        val take = Take(microphone, maxBytes = AudioSpec.bytesFor(60))
        val pcm = async(Dispatchers.Default) { take.record() }
        waitUntil("microphone open") { microphone.open.get() == 1 }
        Thread.sleep(50)

        take.finish()

        assertTrue(pcm.await().isNotEmpty())
        assertEquals(0, microphone.open.get())
    }

    @Test
    fun `finishing before it has started never opens the microphone`() = runBlocking {
        val take = Take(microphone, maxBytes = AudioSpec.bytesFor(60))

        take.finish()

        assertEquals(0, take.record().size)
        assertEquals(0, microphone.opened.get())
    }

    @Test
    fun `cancelling closes the microphone`() = runBlocking {
        val job = launch(Dispatchers.Default) { Take(microphone, AudioSpec.bytesFor(60)).record() }
        waitUntil("microphone open") { microphone.open.get() == 1 }

        job.cancelAndJoin()

        assertEquals(0, microphone.open.get())
    }

    @Test
    fun `stops by itself at the limit`() = runBlocking {
        assertEquals(10_000, Take(microphone, maxBytes = 10_000).record().size)
        assertEquals(0, microphone.open.get())
    }

    @Test
    fun `keeps what was said when the microphone is taken away`() = runBlocking {
        val closed = CompletableDeferred<Unit>()
        val pcm = Take(microphoneThatEndsAfter(reads = 3, closed), AudioSpec.bytesFor(60)).record()

        assertEquals(3 * 1280, pcm.size)
        assertTrue(closed.isCompleted)
    }

    @Test
    fun `a microphone that never gives sound is an error, and is closed`() {
        val closed = CompletableDeferred<Unit>()

        assertThrows(MicrophoneException::class.java) {
            runBlocking { Take(microphoneThatEndsAfter(reads = 0, closed), AudioSpec.bytesFor(60)).record() }
        }
        assertTrue(closed.isCompleted)
    }

    private fun microphoneThatEndsAfter(reads: Int, closed: CompletableDeferred<Unit>) = Microphone {
        object : PcmSource {
            private var left = reads
            override fun start() = Unit
            override fun read(buffer: ByteArray) = if (left-- > 0) buffer.size else -3
            override fun close() { closed.complete(Unit) }
        }
    }
}
