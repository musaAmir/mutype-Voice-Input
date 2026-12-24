package com.voiceinput.assistant.viewmodels

import com.voiceinput.assistant.FakeMicrophone
import com.voiceinput.assistant.FakeTranscriber
import com.voiceinput.assistant.configurationManager
import com.voiceinput.assistant.data.model.AIModel
import com.voiceinput.assistant.data.model.Provider
import com.voiceinput.assistant.data.network.TranscriptionException
import com.voiceinput.assistant.data.repository.VoiceInputRepository
import com.voiceinput.assistant.viewmodels.SettingsViewModel.Event
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SettingsViewModelTest {

    private val manager = configurationManager()

    private fun viewModel(transcriber: FakeTranscriber = FakeTranscriber()) = SettingsViewModel(
        manager,
        VoiceInputRepository(FakeMicrophone(), transcriber) { manager.getCurrentConfig() }
    )

    private fun SettingsViewModel.select(model: AIModel) = onModelSelected(indexOf(model))

    private fun SettingsViewModel.eventFrom(action: suspend () -> Unit): Event = runBlocking {
        val event = async(Dispatchers.Unconfined) { events.first() }
        action()
        event.await()
    }

    @Test
    fun `typing a key doesn't undo the other choices`() {
        val viewModel = viewModel()
        viewModel.select(AIModel.GPT_TRANSCRIBE)
        viewModel.onLanguagesSelected(listOf("sv", "en"))
        viewModel.onTemperatureChanged(0.7f)
        "sk-new".indices.forEach { viewModel.updateApiKey("sk-new".take(it + 1)) }

        assertEquals(
            SettingsUiState(AIModel.GPT_TRANSCRIBE, "sk-new", listOf("en", "sv"), 0.7f),
            viewModel.uiState.value
        )
        assertEquals(Event.SettingsSaved, viewModel.eventFrom { viewModel.saveSettings() })
        assertEquals("sk-new", manager.getCurrentConfig().apiKey)
        assertEquals(AIModel.GPT_TRANSCRIBE, manager.getCurrentConfig().model)
        assertEquals(listOf("en", "sv"), manager.getCurrentConfig().languages)
    }

    @Test
    fun `choosing another provider shows that provider's key`() {
        manager.saveConfiguration(AIModel.WHISPER_1, emptyList(), 0f, mapOf(Provider.GROQ to "gsk_1", Provider.OPENAI to "sk-1"))
        val viewModel = viewModel()
        assertEquals("sk-1", viewModel.uiState.value.apiKey)

        viewModel.updateApiKey("sk-2")
        viewModel.select(AIModel.GROQ_WHISPER_LARGE_V3)
        assertEquals("gsk_1", viewModel.uiState.value.apiKey)
        viewModel.select(AIModel.GEMINI_SPEECH)
        assertEquals("", viewModel.uiState.value.apiKey)
        assertFalse(viewModel.uiState.value.canTestConnection)
        viewModel.select(AIModel.GPT_TRANSCRIBE)
        assertEquals("sk-2", viewModel.uiState.value.apiKey)
    }

    @Test
    fun `the test makes a real request with what is on the screen`() {
        val transcriber = FakeTranscriber { "" }
        val viewModel = viewModel(transcriber)
        viewModel.select(AIModel.GPT_TRANSCRIBE)
        viewModel.updateApiKey(" sk-new\n")

        assertEquals(Event.TestConnectionSuccess, viewModel.eventFrom { viewModel.testConnection() })

        val used = transcriber.configs.single()
        assertEquals("sk-new", used.apiKey)
        assertEquals(AIModel.GPT_TRANSCRIBE, used.model)
        assertTrue(manager.getCurrentConfig().apiKey.isEmpty())
    }

    @Test
    fun `the test says why it failed`() {
        val viewModel = viewModel(FakeTranscriber { throw TranscriptionException("OpenAI didn't accept the API key.", false) })
        viewModel.updateApiKey("sk-wrong")

        assertEquals(
            Event.Failed("OpenAI didn't accept the API key."),
            viewModel.eventFrom { viewModel.testConnection() }
        )
    }
}
