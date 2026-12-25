package com.voiceinput.assistant.services

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class TextFieldTest {

    @Test
    fun `a space separates the text from the word before it`() {
        assertEquals(" and more", TextField.spaced('e', "and more", null))
        assertEquals(" And more", TextField.spaced('.', "And more", ' '))
    }

    @Test
    fun `no space in an empty field, after a space or after an opening sign`() {
        for (before in listOf(null, ' ', '\n', '\u00a0', '(', '"', '@')) assertEquals("text", TextField.spaced(before, "text", null))
    }

    @Test
    fun `a space separates the text from the word after it, but not from a sign`() {
        assertEquals("text ", TextField.spaced(' ', "text", 'm'))
        for (after in listOf(null, ' ', '\n', '.', ',')) assertEquals("text", TextField.spaced(' ', "text", after))
    }

    @Test
    fun `password fields are recognised`() {
        // 0x81, 0xe1 and 0x91 are text, 0x12 is a PIN code.
        for (password in listOf(0x81, 0xe1, 0x91, 0x12)) assertTrue(TextField.isPassword(password))
        // Ordinary text, a chat message, an email address, a search on the web, and a number.
        for (other in listOf(0x1, 0x40041, 0x21, 0xa1, 0x2, 0x0)) assertFalse(TextField.isPassword(other))
    }

    @Test
    fun `a text has arrived when the field ends with it`() {
        assertTrue(TextField.arrived(" See you at seven!", " See you at seven!"))
        // Some fields give fewer characters than they are asked for.
        assertTrue(TextField.arrived(" See you at seven!", "u at seven!"))
        assertTrue(TextField.arrived("Yes", "Yes"))
    }

    @Test
    fun `a text that the field didn't take has not arrived`() {
        for (field in listOf(null, "", "Hello", " See you")) assertFalse(TextField.arrived(" See you at seven!", field))
    }
}
