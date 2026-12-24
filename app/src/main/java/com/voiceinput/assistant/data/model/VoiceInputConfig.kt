package com.voiceinput.assistant.data.model

/** Everything a provider needs to know about one dictation. */
data class VoiceInputConfig(
    val apiKey: String,
    val model: AIModel,
    /** Codes from [Languages]. Empty means that the model detects the language. */
    val languages: List<String> = emptyList(),
    /** Words and names the model may otherwise spell wrong. */
    val vocabulary: List<String> = emptyList(),
    /** Only for [Provider.CUSTOM]. */
    val customUrl: String = "",
    val customModel: String = ""
) {
    val problem: ConfigProblem?
        get() = when {
            model.provider == Provider.CUSTOM ->
                if (CustomServer.endpoint(customUrl) == null) ConfigProblem.NO_SERVER else null
            apiKey.isEmpty() -> ConfigProblem.NO_KEY
            else -> null
        }
}

enum class ConfigProblem { NO_KEY, NO_SERVER }

/** The names are used to store keys, so they must never change. */
enum class Provider(
    val displayName: String,
    val summary: String,
    val maxSeconds: Int,
    val keyUrl: String,
    val keyHint: String,
    val vocabularyNote: String? = null
) {
    GROQ(
        "Groq", "Very fast. Has a free plan.", 10 * 60,
        "https://console.groq.com/keys", "gsk_…"
    ),

    // Files up to 25 MB, which is 13 minutes of this audio. The same goes for Groq.
    OPENAI(
        "OpenAI", "Follows speech that mixes languages.", 10 * 60,
        "https://platform.openai.com/api-keys", "sk-…"
    ),

    // The audio is sent inside the request, which may be 20 MB in all.
    GEMINI(
        "Google Gemini", "Detects and mixes languages.", 6 * 60,
        "https://aistudio.google.com/apikey", "Gemini API key"
    ),
    ELEVENLABS(
        "ElevenLabs", "Over 90 languages. Several at once.", 10 * 60,
        "https://elevenlabs.io/app/settings/api-keys", "ElevenLabs API key",
        vocabularyNote = "ElevenLabs charges extra when words are sent."
    ),
    MISTRAL(
        "Mistral", "European. Two to five languages at once.", 10 * 60,
        "https://console.mistral.ai/api-keys", "Mistral API key"
    ),
    DEEPGRAM(
        "Deepgram", "Fast. Mixes languages.", 10 * 60,
        "https://console.deepgram.com/", "Deepgram API key"
    ),
    ASSEMBLYAI(
        "AssemblyAI", "Mixes languages.", 10 * 60,
        "https://www.assemblyai.com/dashboard/api-keys", "AssemblyAI API key"
    ),

    // Google refuses recordings of about a minute or more in this type of request.
    GOOGLE(
        "Google Cloud Speech", "One language at a time, up to 55 seconds.", 55,
        "https://console.cloud.google.com/apis/credentials", "AIza…"
    ),
    CUSTOM(
        "Your own server", "Anything that speaks OpenAI's format.", 10 * 60,
        "", "Only if your server needs one"
    );

    /** The name when it isn't the first word. */
    val nameInside: String get() = if (this == CUSTOM) "your own server" else displayName

    val models: List<AIModel> get() = AIModel.entries.filter { it.provider == this }
}

/** The ids are saved in settings, so they must never change. */
enum class AIModel(val id: String, val displayName: String, val provider: Provider) {
    GROQ_WHISPER_LARGE_V3_TURBO("whisper-large-v3-turbo", "Whisper Large v3 Turbo, fastest", Provider.GROQ),
    GROQ_WHISPER_LARGE_V3("whisper-large-v3", "Whisper Large v3, most accurate", Provider.GROQ),
    GPT_TRANSCRIBE("gpt-transcribe", "GPT-Transcribe", Provider.OPENAI),
    GEMINI_TRANSCRIBE("gemini-transcribe-1", "Gemini Transcribe 1", Provider.GEMINI),
    SCRIBE_V3("scribe_v3", "Scribe v3", Provider.ELEVENLABS),
    VOXTRAL_MINI_TRANSCRIBE("voxtral-mini-transcribe-3", "Voxtral Mini Transcribe 3", Provider.MISTRAL),
    NOVA_3("nova-3", "Nova-3", Provider.DEEPGRAM),
    UNIVERSAL("universal-3-6-pro", "Universal-3.6 Pro", Provider.ASSEMBLYAI),

    // Has always been Google Cloud Speech, whatever the id says.
    GEMINI_SPEECH("gemini-speech", "Speech-to-Text", Provider.GOOGLE),
    CUSTOM("custom", "Your model", Provider.CUSTOM);

    companion object {
        val default = GROQ_WHISPER_LARGE_V3_TURBO

        // They stop working on February 26, 2027: https://developers.openai.com/api/docs/deprecations
        private val replaced = setOf("whisper-1", "gpt-4o-transcribe", "gpt-4o-mini-transcribe")

        fun fromId(id: String?): AIModel =
            if (id in replaced) GPT_TRANSCRIBE else entries.find { it.id == id } ?: default
    }
}

/** Where one dictation stands. */
sealed class TranscriptionResult {
    data object Recording : TranscriptionResult()
    data object Processing : TranscriptionResult()

    /** [text] is empty when nothing was said. */
    data class Success(val text: String) : TranscriptionResult()

    /** With [canRetry], the recording is still in memory and can be sent again. */
    data class Error(
        val message: String,
        val canRetry: Boolean = false,
        val fix: Fix? = null
    ) : TranscriptionResult()
}

/** Where the user can put an error right. */
enum class Fix { PROVIDER_SETTINGS, MICROPHONE_PERMISSION }
