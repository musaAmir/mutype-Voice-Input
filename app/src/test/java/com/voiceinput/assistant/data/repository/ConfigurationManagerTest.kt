package com.voiceinput.assistant.data.repository

import com.voiceinput.assistant.MemoryStore
import com.voiceinput.assistant.configurationManager
import com.voiceinput.assistant.data.model.AIModel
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
        manager.saveConfiguration(AIModel.GROQ_WHISPER_LARGE_V3, emptyList(), 0f, mapOf(Provider.GROQ to "gsk_1"))
        manager.saveConfiguration(AIModel.GPT_TRANSCRIBE, listOf("en", "sv"), 0f, emptyMap())

        assertEquals("", manager.getCurrentConfig().apiKey)
        assertFalse(manager.isConfigured())
        assertEquals("gsk_1", manager.getApiKey(Provider.GROQ))
        assertEquals(listOf("en", "sv"), manager.getCurrentConfig().languages)
    }

    @Test
    fun `keys are never saved readable`() {
        manager().saveConfiguration(AIModel.WHISPER_1, emptyList(), 0f, mapOf(Provider.OPENAI to " sk-secret \n"))

        assertFalse((prefs.values.values + keys.values.values).any { "sk-secret" in it.toString() })
        assertEquals("sk-secret", manager().getApiKey(Provider.OPENAI))
    }

    @Test
    fun `an empty key removes the saved one`() {
        manager().saveConfiguration(AIModel.WHISPER_1, emptyList(), 0f, mapOf(Provider.OPENAI to "sk-secret"))
        manager().saveConfiguration(AIModel.WHISPER_1, emptyList(), 0f, mapOf(Provider.OPENAI to " "))

        assertTrue(keys.values.isEmpty())
    }

    @Test
    fun `settings from the older version are kept, and its readable key is removed`() {
        saveOldSettings()

        val config = manager().getCurrentConfig()

        assertEquals("gsk_old", config.apiKey)
        assertEquals(AIModel.GROQ_WHISPER_LARGE_V3, config.model)
        assertEquals(listOf("fr"), config.languages)
        assertEquals(0.1f, config.temperature)
        assertFalse(prefs.values.values.any { "gsk_old" in it.toString() })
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
            manager(brokenBox).saveConfiguration(
                AIModel.GPT_TRANSCRIBE, emptyList(), 0f, mapOf(Provider.OPENAI to "sk-secret")
            )
        }
        assertTrue(prefs.values.isEmpty())
        assertTrue(keys.values.isEmpty())
    }

    @Test
    fun `a key that can no longer be read counts as missing`() {
        manager().saveConfiguration(AIModel.WHISPER_1, emptyList(), 0f, mapOf(Provider.OPENAI to "sk-secret"))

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
}
