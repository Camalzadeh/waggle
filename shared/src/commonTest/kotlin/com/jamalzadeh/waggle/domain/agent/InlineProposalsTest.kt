package com.jamalzadeh.waggle.domain.agent

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class InlineProposalsTest {

    // Shape taken from a real Groq answer that skipped the propose_action tool.
    private val answer = """
        **Fix**
        1. Stop Apache.

        *Proposed action (if you choose to stop Apache):*

        ```json
        {
          "action": "stop_service",
          "reason": "Free port 80 so nginx can bind and serve the website",
          "target": "apache2.service"
        }
        ```
    """.trimIndent()

    @Test
    fun findsAFencedJsonProposal() {
        val found = InlineProposals.find(answer)
        assertEquals(1, found.size)
        assertEquals("stop_service", found[0].args[0]["action"])
        assertEquals("apache2.service", found[0].args[0]["target"])
    }

    @Test
    fun replacesTheBlockAndKeepsTheRest() {
        val found = InlineProposals.find(answer)
        val text = InlineProposals.replace(answer, found) { "SENT" }
        assertTrue(text.startsWith("**Fix**"))
        assertTrue("SENT" in text)
        assertFalse("```" in text)
    }

    @Test
    fun findsBareObjectsAndArrays() {
        val bare = """Do this: {"action": "vacuum_journal", "reason": "disk"} and done."""
        assertEquals(1, InlineProposals.find(bare).size)
        val array = "```\n[{\"action\":\"restart_service\",\"target\":\"nginx.service\"},{\"action\":\"start_container\",\"target\":\"redis\"}]\n```"
        assertEquals(2, InlineProposals.find(array).single().args.size)
    }

    @Test
    fun ignoresCodeThatIsNotAProposal() {
        val code = "```bash\nsudo systemctl stop apache2\n```\n```json\n{\"action\": \"rm_rf\", \"target\": \"/\"}\n```"
        assertTrue(InlineProposals.find(code).isEmpty())
    }
}
