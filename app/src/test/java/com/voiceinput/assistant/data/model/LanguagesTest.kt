package com.voiceinput.assistant.data.model

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguagesTest {

    @Test
    fun `reads what the older version saved`() {
        assertEquals(emptyList<String>(), Languages.parse("auto"))
        assertEquals(emptyList<String>(), Languages.parse(null))
        assertEquals(listOf("fr"), Languages.parse("fr"))
    }

    @Test
    fun `several languages survive being saved`() {
        val chosen = listOf("en", "sv")
        assertEquals(chosen, Languages.parse(Languages.format(chosen)))
        assertEquals("English, Swedish", Languages.describe(chosen))
        assertEquals("Auto-detect", Languages.describe(emptyList()))
    }

    @Test
    fun `Google gets the chosen language`() {
        assertEquals("sv-SE", Languages.forGoogle(listOf("sv"), deviceLanguage = "en").googleCode)
        assertEquals("fr-FR", Languages.forGoogle(listOf("fr"), deviceLanguage = "en").googleCode)
    }

    @Test
    fun `Google gets the phone's language when it has to be guessed`() {
        assertEquals("sv-SE", Languages.forGoogle(emptyList(), deviceLanguage = "sv").googleCode)
        assertEquals("sv-SE", Languages.forGoogle(listOf("en", "sv"), deviceLanguage = "sv").googleCode)
        assertEquals("no-NO", Languages.forGoogle(emptyList(), deviceLanguage = "nb").googleCode)
        assertEquals("en-US", Languages.forGoogle(emptyList(), deviceLanguage = "xx").googleCode)
        assertEquals("fr-FR", Languages.forGoogle(listOf("fr", "de"), deviceLanguage = "sv").googleCode)
    }
}
