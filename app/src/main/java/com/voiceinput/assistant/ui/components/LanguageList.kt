package com.voiceinput.assistant.ui.components

import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Checkbox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.core.os.LocaleListCompat
import com.voiceinput.assistant.data.model.Languages
import com.voiceinput.assistant.data.model.Provider

/** None chosen means that the provider detects the language. */
@Composable
fun LanguageList(
    chosen: List<String>,
    provider: Provider,
    onChange: (List<String>) -> Unit,
    modifier: Modifier = Modifier,
    padding: PaddingValues = PaddingValues(0.dp)
) {
    // Decided when the list opens, so that nothing moves while someone is choosing.
    val languages = remember { Languages.likelyFirst(chosen, phoneLanguages()) }
    LazyColumn(modifier, contentPadding = padding) {
        item { Note(languageNote(chosen, provider)) }
        item { RadioRow("Auto-detect", selected = chosen.isEmpty()) { onChange(emptyList()) } }
        items(languages, key = { it.code }) { language ->
            val on = language.code in chosen
            ListRow(
                language.displayName,
                modifier = Modifier.toggleable(on, role = Role.Checkbox) { add ->
                    val codes = if (add) chosen + language.code else chosen - language.code
                    onChange(Languages.all.map { it.code }.filter { it in codes })
                },
                leading = { Checkbox(on, onCheckedChange = null) }
            )
        }
    }
}

private fun phoneLanguages(): List<String> =
    LocaleListCompat.getDefault().let { list -> (0 until list.size()).mapNotNull { list[it]?.language } }

/** What the current provider does with the choice, since they differ. */
fun languageNote(chosen: List<String>, provider: Provider): String {
    val name = if (provider == Provider.CUSTOM) "Your server" else provider.displayName
    return when {
        provider == Provider.GOOGLE ->
            "$name needs one language. With none or several chosen, it gets your phone's language if possible."
        chosen.isNotEmpty() && Languages.forProvider(chosen, provider).isEmpty() ->
            "$name doesn't list all of these, so it will detect the language."
        chosen.size > 1 && (provider == Provider.GROQ || provider == Provider.CUSTOM) ->
            "$name takes one language. With several, it detects which one you speak."
        chosen.size > 1 && provider == Provider.MISTRAL && (chosen.size > 5 || "hi" in chosen) ->
            "$name takes up to five languages, and Hindi only by itself. It will detect the language."
        else -> "Choose the languages you speak, so that they are not mistaken for others."
    }
}
