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
        assertEquals("sv-SE", Languages.forGoogle(listOf("sv"), deviceLanguage = "en").region)
        assertEquals("fr-FR", Languages.forGoogle(listOf("fr"), deviceLanguage = "en").region)
    }

    @Test
    fun `Google gets the phone's language when it has to be guessed`() {
        assertEquals("sv-SE", Languages.forGoogle(emptyList(), deviceLanguage = "sv").region)
        assertEquals("sv-SE", Languages.forGoogle(listOf("en", "sv"), deviceLanguage = "sv").region)
        assertEquals("no-NO", Languages.forGoogle(emptyList(), deviceLanguage = "nb").region)
        assertEquals("en-US", Languages.forGoogle(emptyList(), deviceLanguage = "xx").region)
        assertEquals("fr-FR", Languages.forGoogle(listOf("fr", "de"), deviceLanguage = "sv").region)
    }

    @Test
    fun `a provider that lacks one of the languages is told none of them`() {
        fun codes(provider: Provider, vararg codes: String) =
            Languages.forProvider(codes.toList(), provider).map { it.code }

        assertEquals(listOf("en", "sv"), codes(Provider.ASSEMBLYAI, "sv", "en"))
        assertEquals(emptyList<String>(), codes(Provider.ASSEMBLYAI, "pl", "en"))
        assertEquals(listOf("en", "pl"), codes(Provider.GEMINI, "pl", "en"))
    }

    @Test
    fun `short names fit on a button`() {
        assertEquals("Auto", Languages.short(emptyList()))
        assertEquals("Swedish", Languages.short(listOf("sv")))
        assertEquals("EN + SV", Languages.short(listOf("en", "sv")))
    }

    @Test
    fun `the list starts with the languages that are likely to be chosen`() {
        val codes = Languages.likelyFirst(chosen = listOf("sv"), phone = listOf("nb", "xx")).map { it.code }

        assertEquals(listOf("no", "sv", "ar", "zh"), codes.take(4))
        assertEquals(Languages.all.size, codes.distinct().size)
    }
}
