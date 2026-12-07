package com.jamalzadeh.waggle.data.hive

import com.jamalzadeh.waggle.domain.hive.CommandResult
import com.jamalzadeh.waggle.domain.hive.HostKeyMismatchException
import com.jamalzadeh.waggle.domain.hive.KnownHosts
import com.jamalzadeh.waggle.domain.hive.SshClient
import com.jamalzadeh.waggle.domain.hive.SshConfig
import com.jamalzadeh.waggle.domain.hive.SshPromptResponder
import com.jamalzadeh.waggle.domain.hive.SshSession
import com.jcraft.jsch.ChannelExec
import com.jcraft.jsch.HostKey
import com.jcraft.jsch.HostKeyRepository
import com.jcraft.jsch.JSch
import com.jcraft.jsch.JSchException
import com.jcraft.jsch.Session
import com.jcraft.jsch.UIKeyboardInteractive
import com.jcraft.jsch.UserInfo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withContext
import java.io.ByteArrayOutputStream

/** [SshClient] backed by JSch; shared by the Android and Desktop targets. */
class JschSshClient : SshClient {

    override suspend fun connect(
        config: SshConfig,
        prompts: SshPromptResponder,
        knownHosts: KnownHosts,
    ): SshSession = withContext(Dispatchers.IO) {
        val jsch = JSch()
        config.privateKey?.takeIf { it.isNotBlank() }?.let { key ->
            jsch.addIdentity(
                "waggle-key",
                key.trim().toByteArray(),
                null,
                config.privateKeyPassphrase?.toByteArray(),
            )
        }
        val id = KnownHosts.idFor(config.host, config.port)
        val hostKeys = TrustOnFirstUse(jsch, id, knownHosts)
        // The host key is checked during key exchange, before any password or one-time code is sent.
        jsch.setHostKeyRepository(hostKeys)
        val session = jsch.getSession(config.username, config.host, config.port).apply {
            config.password?.let { setPassword(it.toByteArray()) }
            setConfig("StrictHostKeyChecking", "yes")
            setConfig("PreferredAuthentications", "publickey,keyboard-interactive,password")
            userInfo = PromptingUserInfo(config.password, prompts)
            setServerAliveInterval(15_000)
        }
        try {
            session.connect(config.connectTimeoutMillis)
        } catch (e: JSchException) {
            val mismatch = hostKeys.mismatch
            if (mismatch != null) throw HostKeyMismatchException(id, mismatch.first, mismatch.second)
            throw e
        }
        JschSession(session)
    }
}

/**
 * Trust on first use, enforced inside the key exchange: the first key a server shows is
 * remembered, and a different key later makes JSch abort before authentication starts.
 */
private class TrustOnFirstUse(
    private val jsch: JSch,
    private val id: String,
    private val knownHosts: KnownHosts,
) : HostKeyRepository {

    /** Known and offered fingerprints, when the server showed a different key. */
    @Volatile var mismatch: Pair<String, String>? = null

    override fun check(host: String?, key: ByteArray): Int {
        val offered = HostKey(host ?: id, key).getFingerPrint(jsch)
        val known = knownHosts.fingerprintFor(id)
        return when {
            known == null -> {
                knownHosts.remember(id, offered)
                HostKeyRepository.OK
            }

            known == offered -> HostKeyRepository.OK

            else -> {
                mismatch = known to offered
                HostKeyRepository.CHANGED
            }
        }
    }

    override fun add(hostkey: HostKey?, ui: UserInfo?) = Unit
    override fun remove(host: String?, type: String?) = Unit
    override fun remove(host: String?, type: String?, key: ByteArray?) = Unit
    override fun getKnownHostsRepositoryID(): String = "waggle"
    override fun getHostKey(): Array<HostKey> = emptyArray()
    override fun getHostKey(host: String?, type: String?): Array<HostKey> = emptyArray()
}

private class JschSession(private val session: Session) : SshSession {

    override val isConnected: Boolean get() = session.isConnected

    override suspend fun execute(command: String, timeoutMillis: Long): CommandResult = withContext(Dispatchers.IO) {
        val channel = session.openChannel("exec") as ChannelExec
        val stdout = ByteArrayOutputStream()
        val stderr = ByteArrayOutputStream()
        channel.setCommand(command)
        channel.setInputStream(null)
        channel.setErrStream(stderr)
        val input = channel.inputStream
        channel.connect(timeoutMillis.toInt().coerceAtMost(15_000))
        val deadline = System.currentTimeMillis() + timeoutMillis
        val buffer = ByteArray(8 * 1024)
        try {
            while (true) {
                while (input.available() > 0) {
                    val read = input.read(buffer)
                    if (read < 0) break
                    stdout.write(buffer, 0, read)
                    if (stdout.size() > MAX_OUTPUT_BYTES) break
                }
                if (channel.isClosed && input.available() == 0) break
                if (System.currentTimeMillis() > deadline) {
                    return@withContext CommandResult(124, stdout.toString(Charsets.UTF_8), "Timed out")
                }
                Thread.sleep(25)
            }
            CommandResult(channel.exitStatus, stdout.toString(Charsets.UTF_8), stderr.toString(Charsets.UTF_8))
        } finally {
            channel.disconnect()
        }
    }

    override fun close() {
        session.disconnect()
    }

    private companion object {
        const val MAX_OUTPUT_BYTES = 512 * 1024
    }
}

/**
 * Bridges JSch's blocking callbacks to the suspending [SshPromptResponder].
 * JSch calls these on its own connection thread, never on the UI thread.
 */
private class PromptingUserInfo(
    private val password: String?,
    private val prompts: SshPromptResponder,
) : UserInfo,
    UIKeyboardInteractive {

    private var passphrase: String? = null

    override fun getPassphrase(): String? = passphrase
    override fun getPassword(): String? = password
    override fun promptPassword(message: String): Boolean = password != null
    override fun promptPassphrase(message: String): Boolean {
        passphrase = runBlocking { prompts.answer(message, false) }
        return passphrase != null
    }

    // Host keys are decided by TrustOnFirstUse; never say yes to an unexpected question.
    override fun promptYesNo(message: String): Boolean = false
    override fun showMessage(message: String) = Unit

    override fun promptKeyboardInteractive(
        destination: String,
        name: String,
        instruction: String,
        prompt: Array<String>,
        echo: BooleanArray,
    ): Array<String>? {
        val answers = prompt.mapIndexed { index, text ->
            if (password != null && text.contains("password", ignoreCase = true)) {
                password
            } else {
                runBlocking { prompts.answer(text.trim(), echo.getOrElse(index) { false }) } ?: return null
            }
        }
        return answers.toTypedArray()
    }
}
