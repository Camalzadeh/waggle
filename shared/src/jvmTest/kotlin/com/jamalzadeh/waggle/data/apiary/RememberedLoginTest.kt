package com.jamalzadeh.waggle.data.apiary

import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.domain.hive.AesGcmVault
import com.jamalzadeh.waggle.domain.hive.CommandResult
import com.jamalzadeh.waggle.domain.hive.HiveProfile
import com.jamalzadeh.waggle.domain.hive.KnownHosts
import com.jamalzadeh.waggle.domain.hive.SshClient
import com.jamalzadeh.waggle.domain.hive.SshConfig
import com.jamalzadeh.waggle.domain.hive.SshPromptResponder
import com.jamalzadeh.waggle.domain.hive.SshSession
import com.jamalzadeh.waggle.domain.propolis.Base32
import com.jamalzadeh.waggle.domain.propolis.Totp
import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import javax.crypto.KeyGenerator
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlin.time.Clock

class RememberedLoginTest {

    private class FakeSsh : SshClient {
        val logins = mutableListOf<SshConfig>()
        override suspend fun connect(config: SshConfig, prompts: SshPromptResponder, knownHosts: KnownHosts): SshSession {
            logins += config
            return object : SshSession {
                override val isConnected = true
                override suspend fun execute(command: String, timeoutMillis: Long) = CommandResult(0, "", "")
                override fun close() = Unit
            }
        }
    }

    @Test
    fun aRememberedLoginOpensOnlyWithAFreshPropolisCode() = runTest {
        val store = MapSettings()
        val settings = WaggleSettings(store)
        val secret = Base32.encode(ByteArray(20) { it.toByte() })
        settings.setPropolisSecret(secret)
        val ssh = FakeSsh()
        val key = KeyGenerator.getInstance("AES").apply { init(256) }.generateKey()
        val apiary = Apiary(settings, ssh, backgroundScope, AesGcmVault { key })
        settings.saveHive(HiveProfile("h1", "home", "example.invalid", 22, "bee"))
        runCurrent()

        apiary.connect("h1", "hunter2", null, remember = true)
        assertTrue(apiary.state("h1")!!.remembered)
        assertTrue(store.keys.none { store.getStringOrNull(it)?.contains("hunter2") == true }, "never stored in clear")

        assertEquals(UnlockResult.WrongCode, apiary.unlock("h1", "000000"))
        val code = Totp(Base32.decode(secret)).code(Clock.System.now().epochSeconds)
        assertEquals(UnlockResult.Opened, apiary.unlock("h1", code))
        assertEquals("hunter2", ssh.logins.last().password)
        assertEquals(UnlockResult.WrongCode, apiary.unlock("h1", code), "a code opens once")

        apiary.forgetLogin("h1")
        assertFalse(apiary.state("h1")!!.remembered)
        assertEquals(UnlockResult.Unreadable, apiary.unlock("h1", Totp(Base32.decode(secret)).code(Clock.System.now().epochSeconds + 30)))
    }
}
