package com.jamalzadeh.waggle.domain.hive

/** How to reach a server. Secrets are only written to disk when the beekeeper asks, encrypted (see SecretVault). */
data class SshConfig(
    val host: String,
    val port: Int = 22,
    val username: String,
    val password: String? = null,
    val privateKey: String? = null,
    val privateKeyPassphrase: String? = null,
    val connectTimeoutMillis: Int = 10_000,
)

data class CommandResult(
    val exitCode: Int,
    val stdout: String,
    val stderr: String,
) {
    val isSuccess: Boolean get() = exitCode == 0
}

/**
 * Answers interactive SSH prompts, e.g. the "Verification code:" prompt of a server that uses
 * Google Authenticator through PAM. Returning `null` cancels the login.
 */
fun interface SshPromptResponder {
    suspend fun answer(prompt: String, echo: Boolean): String?
}

/**
 * Trust-on-first-use host key store: the first fingerprint seen for a host is remembered and
 * any later mismatch aborts the connection.
 */
interface KnownHosts {
    fun fingerprintFor(hostKey: String): String?
    fun remember(hostKey: String, fingerprint: String)

    companion object {
        /** The key a host is remembered under, in OpenSSH's `[host]:port` form. */
        fun idFor(host: String, port: Int): String = "[$host]:$port"
    }
}

class HostKeyMismatchException(host: String, expected: String, actual: String) :
    IllegalStateException("Host key for $host changed (expected $expected, got $actual). Refusing to connect.")

interface SshSession : AutoCloseable {
    val isConnected: Boolean
    suspend fun execute(command: String, timeoutMillis: Long = 30_000): CommandResult
}

interface SshClient {
    suspend fun connect(config: SshConfig, prompts: SshPromptResponder, knownHosts: KnownHosts): SshSession
}
