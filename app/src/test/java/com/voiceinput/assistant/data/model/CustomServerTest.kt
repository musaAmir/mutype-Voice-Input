package com.voiceinput.assistant.data.model

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CustomServerTest {

    private fun endpoint(address: String) = CustomServer.endpoint(address)?.toString()

    @Test
    fun `fills in what is usually left out`() {
        assertEquals("https://my.server/v1/audio/transcriptions", endpoint(" my.server "))
        assertEquals("https://my.server/v1/audio/transcriptions", endpoint("https://my.server/v1/"))
        assertEquals("https://my.server/speech?x=1", endpoint("https://my.server/speech?x=1"))
        assertEquals("http://192.168.1.5:8000/v1/audio/transcriptions", endpoint("http://192.168.1.5:8000"))
    }

    @Test
    fun `speech is only sent unencrypted inside a private network`() {
        for (host in listOf("10.0.0.2", "127.0.0.1", "172.16.0.1", "172.31.9.9", "100.100.1.1", "localhost", "mac.local")) {
            assertEquals(host, "http://$host/v1/audio/transcriptions", endpoint("http://$host"))
        }
        for (host in listOf("example.com", "8.8.8.8", "172.32.0.1", "192.169.1.1", "100.128.0.1", "10.0.0.2.evil.com")) {
            assertNull(host, endpoint("http://$host"))
        }
    }

    @Test
    fun `nonsense is not an address`() {
        for (address in listOf("", "   ", "https://", "ftp://my.server", "my server")) assertNull(address, endpoint(address))
    }
}
