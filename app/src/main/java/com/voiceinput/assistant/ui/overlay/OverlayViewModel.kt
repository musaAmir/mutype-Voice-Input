package com.voiceinput.assistant.ui.overlay

import androidx.lifecycle.ViewModel
import com.voiceinput.assistant.data.model.TranscriptionResult
import com.voiceinput.assistant.data.repository.VoiceInputRepository
import com.voiceinput.assistant.data.repository.VoiceSession
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/** Keeps the dictation going when the screen is turned. */
class OverlayViewModel(private val dictations: VoiceInputRepository) : ViewModel() {

    private val _session = MutableStateFlow<VoiceSession?>(null)
    val session: StateFlow<VoiceSession?> = _session.asStateFlow()

    val state: TranscriptionResult? get() = _session.value?.state?.value

    fun start() {
        _session.value = dictations.startSession()
    }

    fun stop() {
        _session.value?.stop()
    }

    fun retry() {
        _session.value?.retry()
    }

    /** Also when Android closes the overlay, so the microphone is never left on. */
    override fun onCleared() {
        _session.value?.cancel()
    }
}
