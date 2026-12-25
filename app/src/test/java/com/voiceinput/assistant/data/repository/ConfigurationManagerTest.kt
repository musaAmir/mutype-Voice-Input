package com.voiceinput.assistant.data.repository

import com.voiceinput.assistant.MemoryStore
import com.voiceinput.assistant.configurationManager
import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.ConfigProblem
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.newKey
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Test
import java.security.KeyStoreException

class ConfigurationManagerTest {

    private val prefs = MemoryStore()
    private val keys = MemoryStore()
    private val deviceKey = newKey()
    private val box = SecretBox { deviceKey }
    private val brokenBox = SecretBox { throw KeyStoreException("not available") }

    private fun manager(box: SecretBox = this.box) = configurationManager(prefs, keys, box)

    private fun saveOldSettings() = prefs.put(
        "current_config" to """{"apiKey":"gsk_old","model":"GROQ_WHISPER_LARGE_V3"}""",
        "api_key" to "gsk_old\n",
        "selected_model" to "whisper-large-v3",
        "selected_language" to "fr",
        "temperature" to 0.1f
    )

    @Test
    fun `each provider keeps its own key`() {
        val manager = manager()
        manager.setApiKey(Provider.GROQ, "gsk_1")
        manager.setModel(AIModel.GPT_TRANSCRIBE)

        assertEquals("", manager.config().apiKey)
        assertEquals(ConfigProblem.NO_KEY, manager.config().problem)
        assertFalse(manager.settings.value.isReady)
        assertEquals("gsk_1", manager.config(AIModel.GROQ_WHISPER_LARGE_V3).apiKey)
        assertEquals(setOf(Provider.GROQ), manager.settings.value.withKey)
    }

    @Test
    fun `a Google Cloud key is never used for Gemini`() {
        prefs.put("selected_model" to "gemini-speech", "api_key" to "AIza_cloud")

        val manager = manager()

        assertEquals(AIModel.GEMINI_SPEECH, manager.config().model)
        assertEquals("AIza_cloud", manager.config().apiKey)
        assertEquals("", manager.config(AIModel.GEMINI_TRANSCRIBE).apiKey)
    }

    @Test
    fun `keys are never saved readable`() {
        manager().setApiKey(Provider.OPENAI, " sk-secret \n")

        assertFalse((prefs.values.values + keys.values.values).any { "sk-secret" in it.toString() })
        assertEquals("sk-secret", manager().getApiKey(Provider.OPENAI))
    }

    @Test
    fun `an empty key removes the saved one`() {
        manager().setApiKey(Provider.OPENAI, "sk-secret")
        manager().setApiKey(Provider.OPENAI, " ")

        assertTrue(keys.values.isEmpty())
    }

    @Test
    fun `settings from the older version are kept, and its readable key is removed`() {
        saveOldSettings()

        val manager = manager()

        assertEquals("gsk_old", manager.config().apiKey)
        assertEquals(AIModel.GROQ_WHISPER_LARGE_V3, manager.config().model)
        assertEquals(listOf("fr"), manager.config().languages)
        assertTrue("no guide after an update", manager.settings.value.guideDone)
        assertFalse(prefs.values.values.any { "gsk_old" in it.toString() })
    }

    @Test
    fun `OpenAI's models that shut down are replaced, with the same key`() {
        for (old in listOf("whisper-1", "gpt-4o-transcribe", "gpt-4o-mini-transcribe")) {
            keys.values.clear()
            prefs.put("selected_model" to old, "api_key" to "sk-old")

            assertEquals(old, AIModel.GPT_TRANSCRIBE, manager().config().model)
            assertEquals(old, "sk-old", manager().config().apiKey)
        }
    }

    @Test
    fun `old themes have a new name`() {
        fun theme(saved: String?) = prefs.put("app_theme" to saved).let { manager().settings.value.theme }

        assertEquals(AppTheme.BLACK, theme("AMOLED_BLACK"))
        assertEquals(AppTheme.DARK, theme("DARK_BLUE"))
        assertEquals(AppTheme.DARK, theme("DARK_GRAY"))
        assertEquals(AppTheme.LIGHT, theme("LIGHT"))
        assertEquals(AppTheme.SYSTEM, theme("SYSTEM"))
    }

    @Test
    fun `the app is dark and mint until something else is chosen`() {
        assertEquals(AppTheme.DARK, manager().settings.value.theme)
        assertEquals(AppColor.MINT, manager().settings.value.color)
    }

    @Test
    fun `the phone's colors are kept if they were turned on before there were others`() {
        prefs.put("phone_colors" to true)
        assertEquals(AppColor.PHONE, manager().settings.value.color)

        manager().setColor(AppColor.MINT)
        assertEquals(AppColor.MINT, manager().settings.value.color)
    }

    @Test
    fun `saving a key during the guide doesn't end it`() {
        manager().setApiKey(Provider.GROQ, "gsk_1")
        assertFalse(manager().settings.value.guideDone)

        manager().setGuideDone()
        manager().setApiKey(Provider.GROQ, "")
        assertTrue(manager().settings.value.guideDone)
    }

    @Test
    fun `everything that is chosen is there after a restart`() {
        manager().apply {
            setModel(AIModel.CUSTOM)
            setLanguages(listOf("sv", "en"))
            setVocabulary(listOf("Amir", "mutype"))
            setCustomServer(" http://192.168.1.5:8000 ", "whisper")
            setTheme(AppTheme.BLACK)
            setColor(AppColor.ORANGE)
            setKeepHistory(false)
        }

        val manager = manager()

        assertEquals(
            Settings(
                AIModel.CUSTOM, listOf("en", "sv"), listOf("Amir", "mutype"), "http://192.168.1.5:8000", "whisper",
                AppTheme.BLACK, AppColor.ORANGE, floatingButton = false, keepHistory = false, guideDone = false,
                withKey = emptySet()
            ),
            manager.settings.value
        )
        assertNull(manager.config().problem)
        assertTrue(manager.settings.value.isReady)
    }

    @Test
    fun `the old key stays until it can be encrypted`() {
        saveOldSettings()

        manager(brokenBox)
        assertEquals("gsk_old\n", prefs.string("api_key"))

        assertEquals("gsk_old", manager().getApiKey(Provider.GROQ))
        assertNull(prefs.string("api_key"))
    }

    @Test
    fun `nothing is saved when a key can't be encrypted`() {
        assertThrows(KeyStoreException::class.java) {
            manager(brokenBox).setApiKey(Provider.OPENAI, "sk-secret")
        }
        assertTrue(prefs.values.isEmpty())
        assertTrue(keys.values.isEmpty())
    }

    @Test
    fun `a key that can no longer be read counts as missing`() {
        manager().setApiKey(Provider.OPENAI, "sk-secret")

        val otherPhone = newKey()
        assertEquals("", manager(SecretBox { otherPhone }).getApiKey(Provider.OPENAI))
    }

    @Test
    fun `the same text is encrypted differently each time, and changes are noticed`() {
        val sealed = box.seal("sk-å")

        assertEquals("sk-å", box.open(sealed))
        assertNotEquals(sealed, box.seal("sk-å"))
        assertNull(box.open(sealed.dropLast(1) + if (sealed.last() == '0') '1' else '0'))
        assertNull(box.open("nonsense"))
    }

    @Test
    fun `the old floating button is remembered until its replacement has been shown`() {
        prefs.put("floating_button_enabled" to true)
        val manager = manager()
        assertTrue(manager.settings.value.floatingButton)
        manager.forgetFloatingButton()
        assertFalse(manager().settings.value.floatingButton)
    }
}
