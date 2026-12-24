package com.voiceinput.assistant.viewmodels

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.voiceinput.assistant.data.model.TranscriptionResult
import com.voiceinput.assistant.data.repository.ConfigurationManager
import com.voiceinput.assistant.data.repository.VoiceInputRepository
import com.voiceinput.assistant.data.repository.VoiceSession
import dagger.hilt.android.lifecycle.HiltViewModel
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch
import javax.inject.Inject

/** Holds the dictation of one screen. It survives rotation, and ends when the screen closes. */
@HiltViewModel
class MainViewModel @Inject constructor(
    private val repository: VoiceInputRepository,
    private val configManager: ConfigurationManager
) : ViewModel() {

    private val _transcriptionState = MutableStateFlow<TranscriptionResult?>(null)

    /** Null until something has been recorded. */
    val transcriptionState: StateFlow<TranscriptionResult?> = _transcriptionState.asStateFlow()

    private val _isRecording = MutableStateFlow(false)
    val isRecording: StateFlow<Boolean> = _isRecording.asStateFlow()

    private var session: VoiceSession? = null
    private var updates: Job? = null

    fun startRecording() {
        if (_isRecording.value) return
        cancel()
        val started = repository.startSession()
        session = started
        show(started.state.value)
        updates = viewModelScope.launch { started.state.collect(::show) }
    }

    /** Ends the recording and transcribes it. */
    fun stopRecording() {
        session?.stop()
    }

    /** Throws the recording away without sending it. */
    fun cancel() {
        updates?.cancel()
        session?.cancel()
        session = null
        show(null)
    }

    /** Sends the recording again after a failed attempt. */
    fun retry() {
        session?.retry()
    }

    fun getCurrentModelDisplay(): String = "Model: ${configManager.getSelectedModel().displayName}"

    fun isConfigured(): Boolean = configManager.isConfigured()

    override fun onCleared() {
        cancel()
    }

    private fun show(result: TranscriptionResult?) {
        _isRecording.value = result is TranscriptionResult.Recording
        _transcriptionState.value = result
    }
}
