package com.voiceinput.assistant.services

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class VoiceKeyboardTest {

    @Test
    fun `it listens at once when someone has just switched to it`() {
        assertTrue(VoiceKeyboard.startsByItself(shownBefore = false, millisSinceSwitch = 300))
    }

    @Test
    fun `it waits for a tap when it has stayed as the keyboard of the phone`() {
        assertFalse(VoiceKeyboard.startsByItself(shownBefore = true, millisSinceSwitch = 300))
    }

    @Test
    fun `it waits for a tap when it was chosen long before a field was opened`() {
        assertFalse(VoiceKeyboard.startsByItself(shownBefore = false, millisSinceSwitch = 60_000))
    }
}
