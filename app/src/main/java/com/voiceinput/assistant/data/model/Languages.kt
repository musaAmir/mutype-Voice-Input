package com.voiceinput.assistant.data.model

/** A language that can be picked in Settings. [googleCode] is what Google Cloud Speech calls it. */
data class Language(val code: String, val displayName: String, val googleCode: String)

object Languages {

    val all: List<Language> = listOf(
        Language("ar", "Arabic", "ar-SA"),
        Language("zh", "Chinese", "cmn-Hans-CN"),
        Language("da", "Danish", "da-DK"),
        Language("en", "English", "en-US"),
        Language("fi", "Finnish", "fi-FI"),
        Language("fr", "French", "fr-FR"),
        Language("de", "German", "de-DE"),
        Language("hi", "Hindi", "hi-IN"),
        Language("it", "Italian", "it-IT"),
        Language("ja", "Japanese", "ja-JP"),
        Language("ko", "Korean", "ko-KR"),
        Language("no", "Norwegian", "no-NO"),
        Language("pt", "Portuguese", "pt-PT"),
        Language("ru", "Russian", "ru-RU"),
        Language("es", "Spanish", "es-ES"),
        Language("sv", "Swedish", "sv-SE")
    )

    /** Reads the saved setting. Also reads the older one, which held one code or "auto". */
    fun parse(saved: String?): List<String> {
        val codes = saved.orEmpty().split(',').map { it.trim() }
        return all.map { it.code }.filter { it in codes }
    }

    fun format(codes: List<String>): String = codes.joinToString(",")

    /** "Auto-detect", or the names of the chosen languages. */
    fun describe(codes: List<String>): String {
        if (codes.isEmpty()) return "Auto-detect"
        return all.filter { it.code in codes }.joinToString(", ") { it.displayName }
    }

    /**
     * Google needs exactly one language and can't detect it, so with none or several
     * chosen, the phone's own language is used when it is among them.
     */
    fun forGoogle(codes: List<String>, deviceLanguage: String): Language {
        val device = if (deviceLanguage == "nb" || deviceLanguage == "nn") "no" else deviceLanguage
        val candidates = if (codes.isEmpty()) all else all.filter { it.code in codes }
        return candidates.find { it.code == device }
            ?: (if (codes.isEmpty()) null else candidates.firstOrNull())
            ?: all.first { it.code == "en" }
    }
}
