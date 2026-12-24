package com.voiceinput.assistant.data.history

import com.google.gson.Gson
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import java.io.File
import java.util.concurrent.Executor

data class HistoryEntry(val id: Long, val text: String, val time: Long, val provider: String)

/**
 * The texts that have been dictated, newest first. Never the audio.
 * All work is done on [executor], which must do one thing at a time.
 */
class HistoryStore(private val file: File, private val executor: Executor) {

    private val _entries = MutableStateFlow<List<HistoryEntry>>(emptyList())
    val entries: StateFlow<List<HistoryEntry>> = _entries.asStateFlow()

    init {
        executor.execute { _entries.value = read() }
    }

    fun add(text: String, provider: String, time: Long = System.currentTimeMillis()) = change { old ->
        val id = maxOf(time, (old.maxOfOrNull { it.id } ?: 0) + 1)
        (listOf(HistoryEntry(id, text, time, provider)) + old).take(MAX_ENTRIES)
    }

    fun remove(id: Long) = change { old -> old.filter { it.id != id } }

    /** Puts back what [remove] or [clear] took away. */
    fun restore(entries: List<HistoryEntry>) = change { old ->
        (old + entries).distinctBy { it.id }.sortedByDescending { it.id }.take(MAX_ENTRIES)
    }

    fun clear() = change { emptyList() }

    private fun change(edit: (List<HistoryEntry>) -> List<HistoryEntry>) = executor.execute {
        val new = edit(_entries.value)
        _entries.value = new
        write(new)
    }

    private fun read(): List<HistoryEntry> = try {
        Gson().fromJson(file.readText(), Array<HistoryEntry>::class.java).orEmpty()
            // Gson fills in null where a field is missing, whatever the type says.
            .filter { @Suppress("SENSELESS_COMPARISON") (it != null && it.text != null && it.provider != null) }
    } catch (e: Exception) {
        emptyList() // No file yet, or a damaged one.
    }

    private fun write(entries: List<HistoryEntry>) {
        try {
            if (entries.isEmpty()) {
                file.delete()
                return
            }
            // Written beside the old one first, so that a full phone or a crash can't cut it short.
            val new = File(file.path + ".new")
            new.writeText(Gson().toJson(entries))
            if (!new.renameTo(file)) new.delete()
        } catch (e: Exception) {
            // The text has already reached the user. History is not worth an error.
        }
    }

    companion object {
        const val MAX_ENTRIES = 500
    }
}
