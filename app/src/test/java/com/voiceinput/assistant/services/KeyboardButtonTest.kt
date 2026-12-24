package com.voiceinput.assistant.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class KeyboardButtonTest {

    private val area = ButtonSpot.Area(width = 1080, height = 2400, keyboardTop = 1500, button = 130, density = 2.5f)

    @Test
    fun `a space separates the text from the word before it`() {
        assertEquals(" and more", KeyboardButton.spaced('e', "and more", null))
        assertEquals(" And more", KeyboardButton.spaced('.', "And more", ' '))
    }

    @Test
    fun `no space in an empty field, after a space or after an opening sign`() {
        for (before in listOf(null, ' ', '\n', '\u00a0', '(', '"', '@')) assertEquals("text", KeyboardButton.spaced(before, "text", null))
    }

    @Test
    fun `a space separates the text from the word after it, but not from a sign`() {
        assertEquals("text ", KeyboardButton.spaced(' ', "text", 'm'))
        for (after in listOf(null, ' ', '\n', '.', ',')) assertEquals("text", KeyboardButton.spaced(' ', "text", after))
    }

    @Test
    fun `password fields are recognised`() {
        // 0x81, 0xe1 and 0x91 are text, 0x12 is a PIN code.
        for (password in listOf(0x81, 0xe1, 0x91, 0x12)) assertTrue(KeyboardButton.isPassword(password))
        // Ordinary text, a chat message, an email address, a search on the web, and a number.
        for (other in listOf(0x1, 0x40041, 0x21, 0xa1, 0x2, 0x0)) assertFalse(KeyboardButton.isPassword(other))
    }

    @Test
    fun `the button is above the keyboard and follows it`() {
        val (x, y) = ButtonSpot(fromRight = 10, aboveKeyboard = 20).corner(area)
        assertEquals(1080 - 130 - 25, x)
        assertEquals(1500 - 130 - 50, y)
        assertEquals(x to y - 300, ButtonSpot(10, 20).corner(area.copy(keyboardTop = 1200)))
    }

    @Test
    fun `it comes back where it was dragged, also on top of the keyboard`() {
        for (corner in listOf(0 to 0, 950 to 1370, 500 to 1700)) {
            assertEquals(corner, ButtonSpot.at(corner.first, corner.second, area).corner(area))
        }
    }

    @Test
    fun `it never leaves the screen when the screen is turned`() {
        val turned = area.copy(width = 2400, height = 1080, keyboardTop = 500)
        assertEquals(0 to 0, ButtonSpot(fromRight = 5000, aboveKeyboard = 5000).corner(turned))
        assertEquals(2270 to 950, ButtonSpot(fromRight = -50, aboveKeyboard = -900).corner(turned))
    }
}
