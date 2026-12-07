package com.jamalzadeh.waggle.domain.hive

import java.util.Base64
import javax.crypto.Cipher
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/** AES-256-GCM with a fresh IV per secret. The platform supplies the key. */
internal class AesGcmVault(private val key: () -> SecretKey) : SecretVault {

    override fun seal(plain: String): String? = runCatching {
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.ENCRYPT_MODE, key())
        val iv = cipher.iv
        val data = cipher.doFinal(plain.encodeToByteArray())
        Base64.getEncoder().encodeToString(byteArrayOf(iv.size.toByte()) + iv + data)
    }.getOrNull()

    override fun open(sealed: String): String? = runCatching {
        val bytes = Base64.getDecoder().decode(sealed)
        val ivSize = bytes[0].toInt()
        val cipher = Cipher.getInstance(TRANSFORMATION)
        cipher.init(Cipher.DECRYPT_MODE, key(), GCMParameterSpec(128, bytes, 1, ivSize))
        cipher.doFinal(bytes, 1 + ivSize, bytes.size - 1 - ivSize).decodeToString()
    }.getOrNull()

    private companion object {
        const val TRANSFORMATION = "AES/GCM/NoPadding"
    }
}
