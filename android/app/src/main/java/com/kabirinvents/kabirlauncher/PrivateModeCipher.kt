package com.kabirinvents.kabirlauncher

import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import org.json.JSONObject
import java.security.KeyStore
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** Envelopes bind a snapshot to its mode ID so records cannot be swapped. */
internal object PrivateModeCipher {
    const val SEALED = "sealed_v1"
    private const val ALIAS = "kabirui.private.home.v1"

    @Synchronized
    private fun key(create: Boolean): SecretKey {
        val keys = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (keys.getKey(ALIAS, null) as? SecretKey)?.let { return it }
        check(create) { "Private home mode key is unavailable" }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").run {
            init(KeyGenParameterSpec.Builder(ALIAS, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT)
                .setBlockModes(KeyProperties.BLOCK_MODE_GCM)
                .setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE)
                .setKeySize(256)
                .build())
            generateKey()
        }
    }

    fun seal(id: String, snapshot: JSONObject): String {
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(create = true))
        cipher.updateAAD(id.toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(snapshot.toString().toByteArray(Charsets.UTF_8))
        return JSONObject()
            .put(PRIVATE_MODE_KEY, true)
            .put(SEALED, Base64.encodeToString(cipher.iv + encrypted, Base64.NO_WRAP))
            .toString()
    }

    fun open(id: String, envelope: JSONObject): JSONObject {
        if (!envelope.has(SEALED)) return envelope
        val encrypted = Base64.decode(envelope.getString(SEALED), Base64.NO_WRAP)
        require(encrypted.size >= 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(create = false), GCMParameterSpec(128, encrypted, 0, 12))
        cipher.updateAAD(id.toByteArray(Charsets.UTF_8))
        return JSONObject(cipher.doFinal(encrypted, 12, encrypted.size - 12).toString(Charsets.UTF_8))
    }

    fun sealBytes(id: String, purpose: String, plain: ByteArray): ByteArray {
        require(id.isNotBlank() && purpose.isNotBlank())
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.ENCRYPT_MODE, key(create = true))
        cipher.updateAAD("asset:$id:$purpose".toByteArray(Charsets.UTF_8))
        val encrypted = cipher.doFinal(plain)
        return cipher.iv + encrypted
    }

    fun openBytes(id: String, purpose: String, sealed: ByteArray): ByteArray {
        require(id.isNotBlank() && purpose.isNotBlank() && sealed.size >= 28)
        val cipher = Cipher.getInstance("AES/GCM/NoPadding")
        cipher.init(Cipher.DECRYPT_MODE, key(create = false), GCMParameterSpec(128, sealed, 0, 12))
        cipher.updateAAD("asset:$id:$purpose".toByteArray(Charsets.UTF_8))
        return cipher.doFinal(sealed, 12, sealed.size - 12)
    }
}
