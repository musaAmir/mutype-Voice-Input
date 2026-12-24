package com.voiceinput.assistant.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class VocabularyTest {

    @Test
    fun `one word on each line, without repeats and forbidden signs`() {
        assertEquals(
            listOf("Amir", "Alder Creek", "b"),
            Vocabulary.parse(" Amir \r\n\n  \namir\nAlder Creek\n<b>\t".replace("<b>", "<b>"))
        )
        assertEquals(100, Vocabulary.parse((1..500).joinToString("\n") { "word$it" }).size)
    }

    @Test
    fun `survives being saved`() {
        val words = listOf("Åsa", "mutype")
        assertEquals(words, Vocabulary.parse(Vocabulary.format(words)))
    }

    @Test
    fun `a prompt holds whole words only`() {
        assertEquals("Amir, mutype", Vocabulary.asPrompt(listOf("Amir", "mutype")))
        assertEquals("Amir", Vocabulary.asPrompt(listOf("Amir", "mutype"), maxLength = 11))
        assertEquals("", Vocabulary.asPrompt(emptyList()))
    }
}
