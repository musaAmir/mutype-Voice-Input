package com.voiceinput.assistant.data.model

import okhttp3.HttpUrl
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull

/** The user's own transcription server. */
object CustomServer {

    /**
     * Where to send the recording, or null if the address can't be used. Speech is only sent
     * without encryption inside a private network. An address without a path gets OpenAI's.
     */
    fun endpoint(address: String): HttpUrl? {
        val typed = address.trim()
        val url = (if ("://" in typed) typed else "https://$typed").toHttpUrlOrNull() ?: return null
        if (!url.isHttps && !isPrivate(url.host)) return null
        return when (url.encodedPath.trimEnd('/')) {
            "" -> url.newBuilder().encodedPath("/v1/audio/transcriptions").build()
            "/v1" -> url.newBuilder().encodedPath("/v1/audio/transcriptions").build()
            else -> url
        }
    }

    fun isPrivate(host: String): Boolean {
        if (host == "localhost" || host.endsWith(".local")) return true
        val parts = host.split('.').map { it.toIntOrNull() ?: return false }
        if (parts.size != 4) return false
        val (a, b) = parts
        return a == 10 || a == 127 || (a == 192 && b == 168) || (a == 172 && b in 16..31) ||
            (a == 100 && b in 64..127) // Tailscale and similar
    }
}
