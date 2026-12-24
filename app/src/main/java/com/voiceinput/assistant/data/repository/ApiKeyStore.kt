package com.voiceinput.assistant.data.repository

import com.voiceinput.assistant.data.model.Provider

/** Keeps one encrypted API key for each provider, so that a key only goes to its own provider. */
class ApiKeyStore(
    private val store: KeyValueStore,
    private val box: SecretBox
) {
    /** Empty when there is no key, or when it can no longer be read and has to be entered again. */
    fun get(provider: Provider): String =
        store.string(provider.name)?.let(box::open).orEmpty()

    /** Throws if the key can't be encrypted. Nothing is saved then. */
    fun set(provider: Provider, apiKey: String) {
        val clean = clean(apiKey)
        store.put(provider.name to if (clean.isEmpty()) null else box.seal(clean))
    }

    companion object {
        /** Pasted keys often bring spaces or a line break, which can't be sent in a request. */
        fun clean(apiKey: String): String = apiKey.filter { it in '!'..'~' }
    }
}
