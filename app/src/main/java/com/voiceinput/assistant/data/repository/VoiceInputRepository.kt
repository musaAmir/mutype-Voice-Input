package com.voiceinput.assistant.data.repository

import com.voiceinput.assistant.data.audio.AudioSpec
import com.voiceinput.assistant.data.audio.Microphone
import com.voiceinput.assistant.data.audio.MicrophoneException
import com.voiceinput.assistant.data.audio.SpeechDetector
import com.voiceinput.assistant.data.audio.Take
import com.voiceinput.assistant.data.audio.WavEncoder
import com.voiceinput.assistant.data.model.ConfigProblem
import com.voiceinput.assistant.data.model.Fix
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
    private val currentConfig: () -> VoiceInputConfig,
    /** Gets every text that a dictation ends with. */
    private val onText: (text: String, config: VoiceInputConfig) -> Unit = { _, _ -> }
) {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    private var latest: VoiceSession? = null

    /** Starts recording. A dictation that is still going is cancelled first. */
    @Synchronized
    fun startSession(): VoiceSession {
        latest?.cancel()
        return VoiceSession(scope, microphone, transcriber, currentConfig(), onText).also {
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
    config: VoiceInputConfig,
    private val onText: (String, VoiceInputConfig) -> Unit
) {
    @Volatile
    private var config = config
    private val _level = MutableStateFlow(0f)
    private val _seconds = MutableStateFlow(0)
    private val take = Take(microphone, AudioSpec.bytesFor(config.model.provider.maxSeconds)) { chunk, length, total ->
        _level.value = SpeechDetector.height(chunk, length)
        _seconds.value = total / AudioSpec.bytesFor(seconds = 1)
    }
    private val _state = MutableStateFlow<TranscriptionResult>(TranscriptionResult.Recording)
    private var job: Job? = null
    private var cancelled = false

    /** Audio that could not be sent, for [retry]. */
    private var unsent: ByteArray? = null

    val state: StateFlow<TranscriptionResult> = _state.asStateFlow()

    /** How loud it is right now, from 0 to 1. */
    val level: StateFlow<Float> = _level.asStateFlow()

    /** How much has been recorded. */
    val seconds: StateFlow<Int> = _seconds.asStateFlow()

    val maxSeconds: Int = config.model.provider.maxSeconds

    /** Changes the languages of what is being said right now. Works until it is sent. */
    fun setLanguages(codes: List<String>) {
        config = config.copy(languages = codes)
    }

    internal fun start() = run {
        config.problem?.let { problem ->
            val message = when (problem) {
                ConfigProblem.NO_KEY -> "No API key yet.\nAdd one to start dictating."
                ConfigProblem.NO_SERVER -> "Your server has no address yet.\nAdd one to start dictating."
            }
            fail(message, fix = Fix.PROVIDER_SETTINGS)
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
        val sentWith = config
        val text = try {
            transcriber.transcribe(wav, sentWith)
        } catch (e: TranscriptionException) {
            fail(e.message, wav.takeIf { e.canRetry }, Fix.PROVIDER_SETTINGS.takeIf { e.inSettings })
            return
        }
        succeed(text, sentWith)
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
                fail(
                    e.message ?: "The microphone could not be used.",
                    fix = Fix.MICROPHONE_PERMISSION.takeIf { e.needsPermission }
                )
            } catch (e: Exception) {
                fail("Something went wrong.\nPlease try again.")
            }
        }
    }

    @Synchronized
    private fun succeed(text: String, sentWith: VoiceInputConfig) {
        if (cancelled) return
        if (text.isNotEmpty()) onText(text, sentWith)
        publish(TranscriptionResult.Success(text))
    }

    @Synchronized
    private fun fail(message: String, retryWith: ByteArray? = null, fix: Fix? = null) {
        if (!cancelled) unsent = retryWith
        publish(TranscriptionResult.Error(message, canRetry = retryWith != null, fix = fix))
    }

    @Synchronized
    private fun publish(result: TranscriptionResult) {
        if (!cancelled) _state.value = result
    }
}
