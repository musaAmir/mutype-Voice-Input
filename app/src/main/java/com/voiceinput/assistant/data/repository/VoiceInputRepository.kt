package com.voiceinput.assistant.data.repository

import com.voiceinput.assistant.data.audio.AudioSpec
import com.voiceinput.assistant.data.audio.Microphone
import com.voiceinput.assistant.data.audio.MicrophoneException
import com.voiceinput.assistant.data.audio.SpeechDetector
import com.voiceinput.assistant.data.audio.Take
import com.voiceinput.assistant.data.audio.WavEncoder
import com.voiceinput.assistant.data.model.TranscriptionResult
import com.voiceinput.assistant.data.model.VoiceInputConfig
import com.voiceinput.assistant.data.network.Transcriber
import com.voiceinput.assistant.data.network.TranscriptionException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

/** Starts dictations. Only one can use the microphone at a time. */
class VoiceInputRepository(
    private val microphone: Microphone,
    private val transcriber: Transcriber,
    private val currentConfig: () -> VoiceInputConfig
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var latest: VoiceSession? = null

    /** Starts recording. A dictation that is still going is cancelled first. */
    @Synchronized
    fun startSession(): VoiceSession {
        latest?.cancel()
        return VoiceSession(scope, microphone, transcriber, currentConfig()).also {
            latest = it
            it.start()
        }
    }

    /** Sends a moment of silence, which fails in the same way as a real dictation would. */
    suspend fun testConnection(config: VoiceInputConfig) {
        transcriber.transcribe(WavEncoder.encode(ByteArray(AudioSpec.bytesFor(seconds = 1))), config)
    }
}

/**
 * One dictation: record, then transcribe. The audio is only ever in memory, and whoever
 * started a dictation can't be affected by an earlier one that is being closed.
 */
class VoiceSession internal constructor(
    private val scope: CoroutineScope,
    microphone: Microphone,
    private val transcriber: Transcriber,
    private val config: VoiceInputConfig
) {
    private val take = Take(microphone, AudioSpec.bytesFor(config.model.provider.maxSeconds))
    private val _state = MutableStateFlow<TranscriptionResult>(TranscriptionResult.Recording)
    private var job: Job? = null
    private var cancelled = false

    /** Audio that could not be sent, for [retry]. */
    private var unsent: ByteArray? = null

    val state: StateFlow<TranscriptionResult> = _state.asStateFlow()

    internal fun start() = run {
        if (config.apiKey.isEmpty()) {
            fail("No API key yet.\nAdd one in Settings.")
            return@run
        }
        val pcm = take.record()
        publish(TranscriptionResult.Processing)
        if (SpeechDetector.hasSpeech(pcm)) {
            send(WavEncoder.encode(pcm))
        } else {
            publish(TranscriptionResult.Success(""))
        }
    }

    /** Ends the recording and transcribes it. */
    fun stop() = take.finish()

    /** Turns off the microphone and throws the audio away. Nothing is sent after this. */
    @Synchronized
    fun cancel() {
        cancelled = true
        unsent = null
        job?.cancel()
    }

    /** Sends the same recording again after an error with canRetry. */
    @Synchronized
    fun retry() {
        val wav = unsent ?: return
        unsent = null
        publish(TranscriptionResult.Processing)
        run { send(wav) }
    }

    private suspend fun send(wav: ByteArray) {
        try {
            publish(TranscriptionResult.Success(transcriber.transcribe(wav, config)))
        } catch (e: TranscriptionException) {
            fail(e.message, wav.takeIf { e.canRetry })
        }
    }

    @Synchronized
    private fun run(work: suspend () -> Unit) {
        if (cancelled) return
        job = scope.launch {
            try {
                work()
            } catch (e: CancellationException) {
                throw e
            } catch (e: MicrophoneException) {
                fail(e.message ?: "The microphone could not be used.")
            } catch (e: Exception) {
                fail("Something went wrong.\nPlease try again.")
            }
        }
    }

    @Synchronized
    private fun fail(message: String, retryWith: ByteArray? = null) {
        if (!cancelled) unsent = retryWith
        publish(TranscriptionResult.Error(message, canRetry = retryWith != null))
    }

    @Synchronized
    private fun publish(result: TranscriptionResult) {
        if (!cancelled) _state.value = result
    }
}
