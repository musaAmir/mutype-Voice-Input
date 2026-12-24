package com.voiceinput.assistant.data.repository

import com.voiceinput.assistant.FakeMicrophone
import com.voiceinput.assistant.FakeTranscriber
import com.voiceinput.assistant.data.audio.WavEncoder
import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Fix
import com.voiceinput.assistant.data.model.TranscriptionResult.Error
import com.voiceinput.assistant.data.model.TranscriptionResult.Processing
import com.voiceinput.assistant.data.model.TranscriptionResult.Recording
import com.voiceinput.assistant.data.model.TranscriptionResult.Success
import com.voiceinput.assistant.data.model.VoiceInputConfig
import com.voiceinput.assistant.data.network.TranscriptionException
import com.voiceinput.assistant.waitUntil
import kotlinx.coroutines.CompletableDeferred
import org.junit.Assert.assertArrayEquals
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.CopyOnWriteArrayList

class VoiceSessionTest {

    private var config = VoiceInputConfig("key", AIModel.GROQ_WHISPER_LARGE_V3_TURBO)
    private val microphone = FakeMicrophone()

    private fun repository(transcriber: FakeTranscriber, microphone: FakeMicrophone = this.microphone) =
        VoiceInputRepository(microphone, transcriber, { config })

    private fun VoiceInputRepository.startAndSpeak(on: FakeMicrophone = microphone): VoiceSession {
        val before = on.opened.get()
        val session = startSession()
        waitUntil("microphone open") { on.opened.get() > before }
        Thread.sleep(60)
        return session
    }

    private fun VoiceSession.waitFor(what: String, isIt: (Any) -> Boolean) =
        waitUntil("$what, still ${state.value}") { isIt(state.value) }

    @Test
    fun `records, then gives the text`() {
        val transcriber = FakeTranscriber()
        val session = repository(transcriber).startAndSpeak()
        assertEquals(Recording, session.state.value)

        session.stop()

        session.waitFor("text") { it == Success("hello") }
        assertEquals(1, transcriber.sent.size)
        assertEquals(0, microphone.open.get())
    }

    @Test
    fun `cancel turns off the microphone and sends nothing`() {
        val transcriber = FakeTranscriber()
        val session = repository(transcriber).startAndSpeak()

        session.cancel()
        session.stop()

        waitUntil("microphone closed") { microphone.open.get() == 0 }
        Thread.sleep(50)
        assertTrue(transcriber.sent.isEmpty())
    }

    @Test
    fun `cancel during transcription ignores the answer`() {
        val answer = CompletableDeferred<String>()
        val transcriber = FakeTranscriber { answer.await() }
        val session = repository(transcriber).startAndSpeak()
        session.stop()
        waitUntil("sent") { transcriber.sent.size == 1 }

        session.cancel()
        answer.complete("too late")

        Thread.sleep(50)
        assertEquals(Processing, session.state.value)
    }

    @Test
    fun `stopping right after starting never leaves the microphone on`() {
        val repository = repository(FakeTranscriber())
        repeat(100) {
            val session = repository.startSession()
            session.stop()
            session.waitFor("end") { it is Success }
            assertEquals(0, microphone.open.get())
        }
    }

    @Test
    fun `cancelling right after starting never leaves the microphone on`() {
        val repository = repository(FakeTranscriber())
        repeat(100) {
            repository.startSession().cancel()
            Thread.sleep(3)
            waitUntil("microphone closed") { microphone.open.get() == 0 }
        }
    }

    @Test
    fun `an old screen that closes late doesn't disturb the new dictation`() {
        val transcriber = FakeTranscriber()
        val repository = repository(transcriber)
        val old = repository.startAndSpeak()
        val new = repository.startAndSpeak()

        old.cancel()
        assertEquals(Recording, new.state.value)
        assertEquals(1, microphone.open.get())
        new.stop()

        new.waitFor("text") { it == Success("hello") }
        assertEquals(1, transcriber.sent.size)
    }

    @Test
    fun `a new dictation contains nothing from an earlier one`() {
        val transcriber = FakeTranscriber()
        val repository = repository(transcriber)
        repository.startAndSpeak()
        Thread.sleep(500)
        val second = repository.startAndSpeak()
        second.stop()
        second.waitFor("text") { it is Success }

        // The first ran for over 500 ms and the second for about 60 ms.
        assertTrue("${transcriber.sent.single().size}", transcriber.sent.single().size < 1280 * 60)
    }

    @Test
    fun `a failed upload can be sent again without speaking again`() {
        val transcriber = FakeTranscriber { attempt ->
            if (attempt == 1) throw TranscriptionException("Couldn't reach Groq.", canRetry = true)
            "hello"
        }
        val session = repository(transcriber).startAndSpeak()
        session.stop()
        session.waitFor("error") { it == Error("Couldn't reach Groq.", canRetry = true) }

        session.retry()

        session.waitFor("text") { it == Success("hello") }
        assertArrayEquals(transcriber.sent[0], transcriber.sent[1])
        assertEquals(1, microphone.opened.get())
        session.retry() // Nothing is left to send.
        Thread.sleep(30)
        assertEquals(2, transcriber.sent.size)
    }

    @Test
    fun `an error that won't pass can't be retried`() {
        val transcriber = FakeTranscriber { throw TranscriptionException("Bad key", canRetry = false) }
        val session = repository(transcriber).startAndSpeak()
        session.stop()
        session.waitFor("error") { it == Error("Bad key") }

        session.retry()

        Thread.sleep(30)
        assertEquals(1, transcriber.sent.size)
    }

    @Test
    fun `silence is not sent`() {
        val transcriber = FakeTranscriber { "Thank you." }
        val silent = FakeMicrophone(ByteArray(1280))
        val session = repository(transcriber, silent).startAndSpeak(silent)

        session.stop()

        session.waitFor("empty text") { it == Success("") }
        assertTrue(transcriber.sent.isEmpty())
    }

    @Test
    fun `a missing key is said before anything is recorded`() {
        config = config.copy(apiKey = "")
        val session = repository(FakeTranscriber()).startSession()

        session.waitFor("error") { it is Error && it.fix == Fix.PROVIDER_SETTINGS }
        assertEquals(0, microphone.opened.get())
    }

    @Test
    fun `stops by itself before Google's limit, and still transcribes`() {
        config = config.copy(model = AIModel.GEMINI_SPEECH)
        val transcriber = FakeTranscriber()
        val fast = FakeMicrophone(millisecondsPerRead = 0)
        val session = repository(transcriber, fast).startSession()

        session.waitFor("text") { it == Success("hello") }

        assertEquals(WavEncoder.HEADER_SIZE + 55 * 32_000, transcriber.sent.single().size)
    }

    @Test
    fun `a language chosen while speaking is the one that is used`() {
        val transcriber = FakeTranscriber()
        val session = repository(transcriber).startAndSpeak()

        session.setLanguages(listOf("sv"))
        session.stop()

        session.waitFor("text") { it is Success }
        assertEquals(listOf("sv"), transcriber.configs.single().languages)
    }

    @Test
    fun `shows how loud it is and for how long`() {
        val session = repository(FakeTranscriber()).startAndSpeak()

        waitUntil("a second") { session.seconds.value >= 1 }
        assertTrue("${session.level.value}", session.level.value in 0.5f..1f)
        session.cancel()

        val silent = FakeMicrophone(ByteArray(1280))
        val quiet = repository(FakeTranscriber(), silent).startAndSpeak(silent)
        assertEquals(0f, quiet.level.value)
        quiet.cancel()
    }

    @Test
    fun `every text is passed on once, and nothing else is`() {
        val texts = CopyOnWriteArrayList<String>()
        var answer = "hello"
        val transcriber = FakeTranscriber { answer }
        val repository = VoiceInputRepository(microphone, transcriber, { config }) { text, _ -> texts += text }

        repository.startAndSpeak().apply { stop(); waitFor("text") { it is Success } }
        repository.startAndSpeak().cancel()
        answer = ""
        repository.startAndSpeak().apply { stop(); waitFor("empty text") { it is Success } }

        assertEquals(listOf("hello"), texts.toList())
    }
}
