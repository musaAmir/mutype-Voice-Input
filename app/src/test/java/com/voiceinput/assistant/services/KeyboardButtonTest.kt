package com.voiceinput.assistant.services

import org.junit.Assert.assertEquals
import org.junit.Test

class KeyboardButtonTest {

    private val area = ButtonSpot.Area(width = 1080, height = 2400, keyboardTop = 1500, button = 130, density = 2.5f)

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
