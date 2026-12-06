package com.jamalzadeh.waggle.domain.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

class ProposalReminderTest {

    // Shape taken from a real Groq answer: Apache was queued, the nginx restart was only written down.
    private val answer = """
        **Fix**
        1. Stop Apache - I have queued a `stop_service` action for `apache2.service`.
        2. Restart nginx so it can bind to port 80: `systemctl restart nginx.service`.
    """.trimIndent()

    @Test
    fun findsAFixThatWasOnlyWrittenDown() {
        val missing = GuardBeeAgent.unqueuedCommands(answer, setOf("Stop service: apache2.service"))
        assertEquals(listOf("systemctl restart nginx.service"), missing)
        assertTrue("1 change(s)" in GuardBeeAgent.reminderFor(missing))
        assertTrue("nginx" !in GuardBeeAgent.reminderFor(missing), "the reminder must not echo answer text")
    }

    @Test
    fun queuedFixesNeedNoReminder() {
        val queued = setOf("Stop service: apache2.service", "Restart service: nginx.service")
        assertTrue(GuardBeeAgent.unqueuedCommands(answer, queued).isEmpty())
        assertTrue(GuardBeeAgent.unqueuedCommands("sudo systemctl stop apache2", queued).isEmpty())
    }

    @Test
    fun readOnlyCommandsAreNotFixes() {
        assertTrue(GuardBeeAgent.unqueuedCommands("Run `systemctl status nginx` to check.", emptySet()).isEmpty())
    }
}
