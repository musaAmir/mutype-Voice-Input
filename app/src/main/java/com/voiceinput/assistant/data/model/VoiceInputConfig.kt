package com.voiceinput.assistant.data.model

data class VoiceInputConfig(
    val apiKey: String,
    val model: AIModel,
    /** Codes from [Languages]. Empty means that the model detects the language. */
    val languages: List<String> = emptyList(),
    val temperature: Float = 0.3f
)

enum class Provider(val displayName: String, val maxSeconds: Int) {
    // OpenAI and Groq take files up to 25 MB, which is 13 minutes of this audio.
    OPENAI("OpenAI", 10 * 60),
    GROQ("Groq", 10 * 60),

    // Google refuses recordings of about a minute or more in this type of request.
    GOOGLE("Google", 55)
}

enum class AIModel(
    val id: String,
    val displayName: String,
    val provider: Provider,
    val description: String,
    val apiKeyLabel: String,
    val apiKeyHint: String,
    val apiKeyDescription: String,
    val supportsMultipleLanguages: Boolean = true,
    val isRecommended: Boolean = false
) {
    // OpenAI. The three older models stop working on February 26, 2027:
    // https://developers.openai.com/api/docs/deprecations
    GPT_TRANSCRIBE(
        id = "gpt-transcribe",
        displayName = "GPT-Transcribe",
        provider = Provider.OPENAI,
        description = "OpenAI's current transcription model. Follows speech that mixes the languages you choose.",
        apiKeyLabel = "OpenAI API Key",
        apiKeyHint = "sk-...",
        apiKeyDescription = "Get your API key from https://platform.openai.com/api-keys",
        isRecommended = true
    ),
    WHISPER_1(
        id = "whisper-1",
        displayName = "Whisper v1, ends Feb 26, 2027",
        provider = Provider.OPENAI,
        description = "Original Whisper model. Supports 99+ languages with good accuracy. Legacy model.",
        apiKeyLabel = "OpenAI API Key",
        apiKeyHint = "sk-...",
        apiKeyDescription = "Get your API key from https://platform.openai.com/api-keys",
        isRecommended = false
    ),
    GPT_4O_TRANSCRIBE(
        id = "gpt-4o-transcribe",
        displayName = "GPT-4o Transcribe, ends Feb 26, 2027",
        provider = Provider.OPENAI,
        description = "Older OpenAI transcription model with good accuracy, better accent recognition, and reduced hallucinations compared to Whisper.",
        apiKeyLabel = "OpenAI API Key",
        apiKeyHint = "sk-...",
        apiKeyDescription = "Get your API key from https://platform.openai.com/api-keys",
        isRecommended = false
    ),
    GPT_4O_MINI_TRANSCRIBE(
        id = "gpt-4o-mini-transcribe",
        displayName = "GPT-4o Mini Transcribe, ends Feb 26, 2027",
        provider = Provider.OPENAI,
        description = "Faster and more cost-effective transcription model with excellent accuracy. Best balance of speed, cost, and quality.",
        apiKeyLabel = "OpenAI API Key",
        apiKeyHint = "sk-...",
        apiKeyDescription = "Get your API key from https://platform.openai.com/api-keys",
        isRecommended = false
    ),
    
    // Google Speech API
    GEMINI_SPEECH(
        id = "gemini-speech",
        displayName = "Google Cloud Speech",
        provider = Provider.GOOGLE,
        description = "Google Cloud Speech-to-Text API with high accuracy and 125+ language support.",
        apiKeyLabel = "Google Cloud API Key",
        apiKeyHint = "AIza...",
        apiKeyDescription = "Get your API key from Google Cloud Console > APIs & Services > Credentials",
        isRecommended = true
    ),
    
    // Groq Models - Ultra Fast Whisper
    GROQ_WHISPER_LARGE_V3(
        id = "whisper-large-v3",
        displayName = "Groq Whisper Large v3",
        provider = Provider.GROQ,
        description = "Ultra-fast Whisper Large v3 model hosted by Groq. Lightning speed with excellent accuracy.",
        apiKeyLabel = "Groq API Key",
        apiKeyHint = "gsk_...",
        apiKeyDescription = "Get your API key from https://console.groq.com/keys",
        isRecommended = true
    ),
    GROQ_WHISPER_LARGE_V3_TURBO(
        id = "whisper-large-v3-turbo",
        displayName = "Groq Whisper Large v3 Turbo",
        provider = Provider.GROQ,
        description = "Fastest Whisper model available. Optimized for speed while maintaining high accuracy.",
        apiKeyLabel = "Groq API Key",
        apiKeyHint = "gsk_...",
        apiKeyDescription = "Get your API key from https://console.groq.com/keys",
        isRecommended = true
    )
}

/** Where one dictation stands. */
sealed class TranscriptionResult {
    object Recording : TranscriptionResult()
    object Processing : TranscriptionResult()

    /** [text] is empty when nothing was said. */
    data class Success(val text: String) : TranscriptionResult()

    /** With [canRetry], the recording is still in memory and can be sent again. */
    data class Error(val message: String, val canRetry: Boolean = false) : TranscriptionResult()
}
