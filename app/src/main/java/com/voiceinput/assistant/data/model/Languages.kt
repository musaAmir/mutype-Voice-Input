package com.voiceinput.assistant.data.model

import com.voiceinput.assistant.data.model.Provider.ASSEMBLYAI
import com.voiceinput.assistant.data.model.Provider.GEMINI

/**
 * A language that can be picked. [region] is what Google calls it.
 * [notIn] lists the providers that don't name it, which are left to detect it instead:
 * several refuse a whole request over one unknown code.
 */
data class Language(
    val code: String,
    val displayName: String,
    val region: String,
    val notIn: Set<Provider> = emptySet()
)

object Languages {

    val all: List<Language> = listOf(
        Language("ar", "Arabic", "ar-EG"),
        Language("zh", "Chinese", "cmn-Hans-CN"),
        Language("cs", "Czech", "cs-CZ", setOf(ASSEMBLYAI)),
        Language("da", "Danish", "da-DK"),
        Language("nl", "Dutch", "nl-NL"),
        Language("en", "English", "en-US"),
        Language("fi", "Finnish", "fi-FI"),
        Language("fr", "French", "fr-FR"),
        Language("de", "German", "de-DE"),
        Language("hi", "Hindi", "hi-IN"),
        Language("hu", "Hungarian", "hu-HU", setOf(ASSEMBLYAI)),
        Language("id", "Indonesian", "id-ID", setOf(ASSEMBLYAI)),
        Language("it", "Italian", "it-IT"),
        Language("ja", "Japanese", "ja-JP"),
        Language("ko", "Korean", "ko-KR"),
        Language("no", "Norwegian", "no-NO"),
        Language("fa", "Persian", "fa-IR", setOf(GEMINI)),
        Language("pl", "Polish", "pl-PL", setOf(ASSEMBLYAI)),
        Language("pt", "Portuguese", "pt-PT"),
        Language("ro", "Romanian", "ro-RO"),
        Language("ru", "Russian", "ru-RU"),
        Language("es", "Spanish", "es-ES"),
        Language("sv", "Swedish", "sv-SE"),
        Language("th", "Thai", "th-TH", setOf(ASSEMBLYAI)),
        Language("tr", "Turkish", "tr-TR"),
        Language("uk", "Ukrainian", "uk-UA", setOf(ASSEMBLYAI)),
        Language("vi", "Vietnamese", "vi-VN")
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

    /** For small places: "Auto", "Swedish" or "SV + EN". */
    fun short(codes: List<String>): String = when (codes.size) {
        0 -> "Auto"
        1 -> describe(codes)
        else -> codes.joinToString(" + ") { it.uppercase() }
    }

    /** Every language, starting with the [chosen] ones and those the phone is set to. */
    fun likelyFirst(chosen: List<String>, phone: List<String>): List<Language> {
        val likely = chosen + phone.map { if (it == "nb" || it == "nn") "no" else it }
        return all.sortedByDescending { it.code in likely }
    }

    /**
     * The chosen languages that [provider] can be told about. Empty if it lacks one of them:
     * naming only the others would push it away from the one that is missing.
     */
    fun forProvider(codes: List<String>, provider: Provider): List<Language> {
        val chosen = all.filter { it.code in codes }
        return if (chosen.any { provider in it.notIn }) emptyList() else chosen
    }

    /**
     * Google Cloud needs exactly one language and can't detect it, so with none or several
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
