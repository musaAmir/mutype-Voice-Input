package com.voiceinput.assistant.data.repository

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import java.security.GeneralSecurityException
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Encrypts short texts with AES-GCM, using a key that it gets when it needs it. */
class SecretBox(private val key: () -> SecretKey) {

    /** Throws if the text can't be encrypted. */
    fun seal(text: String): String {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val encrypted = cipher.doFinal(text.toByteArray(Charsets.UTF_8))
        return toHex(cipher.iv) + ":" + toHex(encrypted)
    }

    /** Null if the text was changed or encrypted with a key that is gone. */
    fun open(sealed: String): String? = try {
        val (iv, encrypted) = sealed.split(':').map(::fromHex)
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(TAG_BITS, iv))
        String(cipher.doFinal(encrypted), Charsets.UTF_8)
    } catch (e: Exception) {
        null
    }

    private fun toHex(bytes: ByteArray) = bytes.joinToString("") { "%02x".format(it) }

    private fun fromHex(hex: String) = ByteArray(hex.length / 2) {
        hex.substring(2 * it, 2 * it + 2).toInt(16).toByte()
    }

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
        const val TAG_BITS = 128
    }
}

/** A key that Android makes and keeps. It never leaves the phone, and no app can read it. */
object DeviceKey {

    private const val KEYSTORE = "AndroidKeyStore"
    private const val ALIAS = "voice_input_api_keys"

    @Synchronized
    @Throws(GeneralSecurityException::class)
    fun get(): SecretKey {
        val store = KeyStore.getInstance(KEYSTORE).apply { load(null) }
        (store.getKey(ALIAS, null) as? SecretKey)?.let { return it }

        val generator = KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, KEYSTORE)
        generator.init(
            KeyGenParameterSpec.Builder(
                ALIAS,
                KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT
            )
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .build()
        )
        return generator.generateKey()
    }
}
