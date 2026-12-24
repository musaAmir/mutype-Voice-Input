package com.voiceinput.assistant.data.repository

import android.content.SharedPreferences

/** The part of SharedPreferences that the app uses, so that settings can be tested without a phone. */
interface KeyValueStore {
    fun string(key: String): String?
    fun int(key: String, default: Int): Int
    fun float(key: String, default: Float): Float
    fun boolean(key: String, default: Boolean): Boolean

    /** Saves all [changes] together. Null removes a value. */
    fun put(vararg changes: Pair<String, Any?>)
}

class PreferencesStore(private val prefs: SharedPreferences) : KeyValueStore {

    override fun string(key: String): String? = prefs.getString(key, null)
    override fun int(key: String, default: Int): Int = prefs.getInt(key, default)
    override fun float(key: String, default: Float): Float = prefs.getFloat(key, default)
    override fun boolean(key: String, default: Boolean): Boolean = prefs.getBoolean(key, default)

    override fun put(vararg changes: Pair<String, Any?>) {
        val editor = prefs.edit()
        for ((key, value) in changes) {
            when (value) {
                null -> editor.remove(key)
                is String -> editor.putString(key, value)
                is Int -> editor.putInt(key, value)
                is Float -> editor.putFloat(key, value)
                is Boolean -> editor.putBoolean(key, value)
                else -> throw IllegalArgumentException("Can't save $key as ${value.javaClass}")
            }
        }
        editor.apply()
    }
}
