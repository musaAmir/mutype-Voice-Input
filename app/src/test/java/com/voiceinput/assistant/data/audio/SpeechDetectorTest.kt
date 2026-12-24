package com.voiceinput.assistant.data.audio

import com.voiceinput.assistant.tone
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SpeechDetectorTest {

    private fun heard(pcm: ByteArray) = SpeechDetector.hasSpeech(pcm)

    @Test
    fun `nothing recorded or a muted microphone is silence`() {
        assertFalse(heard(ByteArray(0)))
        assertFalse(heard(ByteArray(AudioSpec.bytesFor(3))))
    }

    @Test
    fun `an even, very faint hiss is silence`() {
        assertFalse(heard(tone(3000, -70.0)))
        assertFalse(heard(tone(3000, -58.0)))
    }

    @Test
    fun `a constant offset from the microphone is silence`() {
        assertFalse(heard(tone(3000, -70.0, offset = 900)))
    }

    @Test
    fun `a click is not speech`() {
        assertFalse(heard(tone(1000, -70.0) + tone(30, -20.0) + tone(1000, -70.0)))
    }

    @Test
    fun `normal speech is heard, also without a pause`() {
        assertTrue(heard(tone(3000, -25.0)))
        assertTrue(heard(tone(1000, -60.0) + tone(400, -25.0) + tone(1000, -60.0)))
    }

    @Test
    fun `a single short word in a long silence is heard`() {
        assertTrue(heard(tone(10_000, -65.0) + tone(200, -30.0) + tone(10_000, -65.0)))
    }

    @Test
    fun `a whisper that stands out from a quiet room is heard`() {
        assertTrue(heard(tone(1000, -72.0) + tone(500, -57.0) + tone(1000, -72.0)))
    }

    @Test
    fun `speech in a noisy place is heard`() {
        assertTrue(heard(tone(1000, -35.0) + tone(500, -25.0) + tone(1000, -35.0)))
    }
}
