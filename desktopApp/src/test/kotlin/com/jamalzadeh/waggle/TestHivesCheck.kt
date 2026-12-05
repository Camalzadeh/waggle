package com.jamalzadeh.waggle

import com.jamalzadeh.waggle.data.hive.JschSshClient
import com.jamalzadeh.waggle.data.hive.SshHive
import com.jamalzadeh.waggle.domain.hive.KnownHosts
import com.jamalzadeh.waggle.domain.hive.SshConfig
import com.jamalzadeh.waggle.domain.hive.SshPromptResponder
import com.jamalzadeh.waggle.domain.monitor.HealthAssessment
import com.jamalzadeh.waggle.domain.propolis.Base32
import com.jamalzadeh.waggle.domain.propolis.Totp
import kotlinx.coroutines.runBlocking
import kotlin.test.Test
import kotlin.test.assertTrue

/**
 * Connects to the Docker test hives in docker/compose.yml with the real SSH client.
 * Runs only when asked: ./gradlew :desktopApp:test -Phives=true
 */
class TestHivesCheck {

    private val enabled = System.getProperty("waggle.hives") == "true"

    private class MemoryKnownHosts : KnownHosts {
        private val keys = mutableMapOf<String, String>()
        override fun fingerprintFor(hostKey: String) = keys[hostKey]
        override fun remember(hostKey: String, fingerprint: String) {
            keys[hostKey] = fingerprint
        }
    }

    @Test
    fun plainHive() {
        if (!enabled) return
        runBlocking {
            val session = JschSshClient().connect(
                SshConfig(host = "localhost", port = 2222, username = "beekeeper", password = "waggle"),
                { _, _ -> null },
                MemoryKnownHosts(),
            )
            val snapshot = SshHive(session, "plain-hive").snapshot()
            println("plain-hive: $snapshot")
            println("vitality: ${HealthAssessment.score(snapshot)}")
            assertTrue(snapshot.cpuCores > 0)
            assertTrue(snapshot.memory.totalKb > 0)
            session.close()
        }
    }

    @Test
    fun mfaHive() {
        if (!enabled) return
        val prompts = mutableListOf<String>()
        val totp = Totp(Base32.decode("JBSWY3DPEHPK3PXP"))
        runBlocking {
            val session = JschSshClient().connect(
                SshConfig(host = "localhost", port = 2223, username = "beekeeper", password = "waggle"),
                SshPromptResponder { prompt, _ ->
                    prompts += prompt
                    totp.code(System.currentTimeMillis() / 1000)
                },
                MemoryKnownHosts(),
            )
            val snapshot = SshHive(session, "mfa-hive").snapshot()
            println("mfa-hive prompts: $prompts")
            println("mfa-hive: ${snapshot.hostname}, ${snapshot.osName}")
            assertTrue(prompts.any { it.contains("code", ignoreCase = true) })
            session.close()
        }
    }
}
