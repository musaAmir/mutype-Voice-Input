package com.voiceinput.assistant.data.history

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder
import java.io.File

class HistoryStoreTest {

    @get:Rule
    val folder = TemporaryFolder()

    private val file get() = File(folder.root, "history.json")
    private fun store() = HistoryStore(file) { it.run() }
    private fun HistoryStore.texts() = entries.value.map { it.text }

    @Test
    fun `keeps texts after a restart, newest first`() {
        store().apply { add("one", "Groq", time = 1000); add("två 🎤", "OpenAI", time = 2000) }

        assertEquals(listOf("två 🎤", "one"), store().texts())
        assertEquals("OpenAI", store().entries.value.first().provider)
        assertEquals(listOf("history.json"), folder.root.list()!!.toList())
    }

    @Test
    fun `two texts in the same moment are two entries`() {
        val store = store().apply { repeat(3) { add("same", "Groq", time = 5) } }

        assertEquals(3, store.entries.value.map { it.id }.distinct().size)
    }

    @Test
    fun `what is removed can be put back where it was`() {
        val store = store().apply { listOf("a", "b", "c").forEachIndexed { i, it -> add(it, "Groq", time = i + 1L) } }
        val b = store.entries.value[1]

        store.remove(b.id)
        assertEquals(listOf("c", "a"), store().texts())
        store.restore(listOf(b))
        assertEquals(listOf("c", "b", "a"), store().texts())

        val all = store.entries.value
        store.clear()
        assertFalse(file.exists())
        store.restore(all)
        assertEquals(listOf("c", "b", "a"), store().texts())
    }

    @Test
    fun `the oldest go when there are too many`() {
        val store = store().apply { for (i in 1..510) add("$i", "Groq", time = i.toLong()) }

        assertEquals(500, store.entries.value.size)
        assertEquals("510", store.texts().first())
    }

    @Test
    fun `a damaged file doesn't stop the app`() {
        for (content in listOf("", "{", "[null]", """[{"id":1}]""", """{"a":1}""")) {
            file.writeText(content)
            assertTrue(content, store().entries.value.isEmpty())
        }
        store().add("new", "Groq")
        assertEquals(listOf("new"), store().texts())
    }
}
