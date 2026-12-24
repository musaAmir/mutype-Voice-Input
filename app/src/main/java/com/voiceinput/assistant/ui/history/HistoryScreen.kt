package com.voiceinput.assistant.ui.history

import android.text.format.DateUtils
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.SnackbarDuration
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.SnackbarResult
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.voiceinput.assistant.R
import com.voiceinput.assistant.data.history.HistoryEntry
import com.voiceinput.assistant.data.history.HistoryStore
import com.voiceinput.assistant.data.repository.Settings
import com.voiceinput.assistant.ui.components.AppIcon
import com.voiceinput.assistant.ui.components.IconAction
import com.voiceinput.assistant.ui.components.Note
import com.voiceinput.assistant.ui.components.Screen
import com.voiceinput.assistant.ui.components.copy
import com.voiceinput.assistant.ui.components.share
import kotlinx.coroutines.launch

@Composable
fun HistoryScreen(store: HistoryStore, entries: List<HistoryEntry>, settings: Settings, onBack: () -> Unit) {
    var search by rememberSaveable { mutableStateOf("") }
    var asking by rememberSaveable { mutableStateOf(false) }
    val snackbar = remember { SnackbarHostState() }
    val scope = rememberCoroutineScope()
    val found = remember(entries, search) { entries.filter { it.text.contains(search.trim(), ignoreCase = true) } }

    fun offerUndo(message: String, removed: List<HistoryEntry>) {
        scope.launch {
            snackbar.currentSnackbarData?.dismiss()
            if (snackbar.showSnackbar(message, "Undo", duration = SnackbarDuration.Long) == SnackbarResult.ActionPerformed) {
                store.restore(removed)
            }
        }
    }

    Screen(
        "History", onBack, snackbar = snackbar,
        actions = { if (entries.isNotEmpty()) TextButton({ asking = true }) { Text("Delete all") } }
    ) { padding ->
        LazyColumn(Modifier.fillMaxSize().imePadding(), contentPadding = padding) {
            if (entries.isNotEmpty()) item {
                OutlinedTextField(
                    search, { search = it }, Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                    placeholder = { Text("Search your texts") },
                    leadingIcon = { AppIcon(R.drawable.ic_search, null) },
                    trailingIcon = { if (search.isNotEmpty()) IconAction(R.drawable.ic_close, "Clear search") { search = "" } },
                    singleLine = true, shape = RoundedCornerShape(28.dp)
                )
            }
            if (found.isEmpty()) item {
                Note(
                    when {
                        entries.isNotEmpty() -> "No text contains \"${search.trim()}\"."
                        settings.keepHistory -> "Texts you dictate show up here. They stay on this phone."
                        else -> "History is off. You can turn it on in Settings."
                    }
                )
            }
            items(found, key = { it.id }) { entry ->
                HistoryRow(entry, Modifier.animateItem(), onDelete = {
                    store.remove(entry.id)
                    offerUndo("Text deleted", listOf(entry))
                })
            }
        }
    }

    if (asking) AlertDialog(
        onDismissRequest = { asking = false },
        title = { Text("Delete all texts?") },
        text = { Text(if (entries.size == 1) "One text will be deleted from this phone." else "${entries.size} texts will be deleted from this phone.") },
        confirmButton = {
            TextButton({
                asking = false
                store.clear()
                offerUndo("All texts deleted", entries)
            }) { Text("Delete all") }
        },
        dismissButton = { TextButton({ asking = false }) { Text("Keep") } }
    )
}

/** A text that a tap copies. */
@Composable
fun HistoryRow(
    entry: HistoryEntry,
    modifier: Modifier = Modifier,
    maxLines: Int = Int.MAX_VALUE,
    overflow: TextOverflow = TextOverflow.Clip,
    onDelete: (() -> Unit)? = null
) {
    val context = LocalContext.current
    val copy = { context.copy(entry.text) }
    Column(
        modifier.clickable(onClickLabel = "Copy", onClick = copy).fillMaxWidth()
            .padding(start = 20.dp, end = 8.dp, top = 12.dp, bottom = 4.dp)
    ) {
        Text(entry.text, Modifier.padding(end = 12.dp), maxLines = maxLines, overflow = overflow)
        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.End) {
            val now = System.currentTimeMillis()
            val time = if (now - entry.time < DateUtils.MINUTE_IN_MILLIS) "Just now"
            else DateUtils.getRelativeTimeSpanString(entry.time, now, DateUtils.MINUTE_IN_MILLIS)
            Text(
                "$time, ${entry.provider}", Modifier.weight(1f),
                style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant
            )
            IconAction(R.drawable.ic_copy, "Copy", copy)
            if (onDelete != null) {
                IconAction(R.drawable.ic_share, "Share") { context.share(entry.text) }
                IconAction(R.drawable.ic_delete, "Delete", onDelete)
            }
        }
    }
}
