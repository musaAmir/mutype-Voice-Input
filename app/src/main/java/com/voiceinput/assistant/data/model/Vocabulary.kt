package com.voiceinput.assistant.data.model

/** The user's own words and names, one on each line. */
object Vocabulary {

    const val MAX_WORDS = 100

    fun parse(text: String): List<String> = text.lines()
        // OpenAI refuses the whole request over one of these signs.
        .map { line -> line.filter { it != '<' && it != '>' && !it.isISOControl() }.trim() }
        .filter { it.isNotEmpty() }
        .distinctBy { it.lowercase() }
        .take(MAX_WORDS)

    fun format(words: List<String>): String = words.joinToString("\n")

    /** As many whole words as fit, for models that take them as a sentence. */
    fun asPrompt(words: List<String>, maxLength: Int = 500): String {
        val prompt = StringBuilder()
        for (word in words) {
            val next = if (prompt.isEmpty()) word else ", $word"
            if (prompt.length + next.length > maxLength) break
            prompt.append(next)
        }
        return prompt.toString()
    }
}
