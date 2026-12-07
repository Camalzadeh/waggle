package com.jamalzadeh.waggle.domain.hive

/**
 * Encrypts an SSH password or key that the beekeeper chose to remember on this device. The key
 * that encrypts it never sits in Waggle's settings: on Android it lives in the Android Keystore,
 * on desktop in a separate file readable only by the user (like the keys in `~/.ssh`).
 */
interface SecretVault {
    fun seal(plain: String): String?
    fun open(sealed: String): String?
}

/** A vault that remembers nothing; used where no platform vault exists. */
object NoVault : SecretVault {
    override fun seal(plain: String): String? = null
    override fun open(sealed: String): String? = null
}

expect fun createSecretVault(): SecretVault
