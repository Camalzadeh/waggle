package com.jamalzadeh.waggle.domain.hive

import java.io.File
import java.nio.file.Files
import java.nio.file.attribute.PosixFilePermissions
import java.security.SecureRandom
import javax.crypto.SecretKey
import javax.crypto.spec.SecretKeySpec

/**
 * The key is a random 256-bit file in the user's home folder, readable only by the user, the same
 * protection the SSH client gives `~/.ssh/id_*`. It is kept apart from Waggle's settings, so the
 * settings alone never reveal a saved password.
 */
actual fun createSecretVault(): SecretVault = AesGcmVault { desktopKey() }

private fun desktopKey(): SecretKey {
    val file = File(System.getProperty("user.home"), ".waggle/vault.key")
    if (!file.exists()) {
        file.parentFile.mkdirs()
        val bytes = ByteArray(32).also { SecureRandom().nextBytes(it) }
        file.writeBytes(bytes)
        restrictToOwner(file)
    }
    return SecretKeySpec(file.readBytes(), "AES")
}

private fun restrictToOwner(file: File) {
    runCatching { Files.setPosixFilePermissions(file.toPath(), PosixFilePermissions.fromString("rw-------")) }
        .onFailure {
            // Windows: the home folder is already private to the user; drop access for everyone else too.
            file.setReadable(false, false)
            file.setWritable(false, false)
            file.setReadable(true, true)
            file.setWritable(true, true)
        }
}
