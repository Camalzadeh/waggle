package com.jamalzadeh.waggle.domain.agent

import com.jamalzadeh.waggle.domain.llm.LlmClient
import com.jamalzadeh.waggle.domain.llm.LlmRequest
import com.jamalzadeh.waggle.domain.llm.LlmResponse
import com.jamalzadeh.waggle.domain.llm.TokenUsage
import com.jamalzadeh.waggle.domain.llm.ToolCall
import com.jamalzadeh.waggle.domain.llm.ToolOutput
import com.jamalzadeh.waggle.domain.llm.Turn
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ContextFolderTest {

    private class Summariser(private val summary: String) : LlmClient {
        var calls = 0
        override val modelName = "fake"
        override suspend fun generate(request: LlmRequest): LlmResponse {
            calls++
            return LlmResponse(Turn.Model(JsonObject(emptyMap()), summary, emptyList()), TokenUsage(700, 120))
        }
    }

    private fun call(i: Int) = Turn.Model(JsonObject(emptyMap()), null, listOf(ToolCall("read_logs", mapOf("unit" to "u$i"))))
    private fun result(text: String) = Turn.ToolResults(listOf(ToolOutput("read_logs", text)))

    /** Plays a conversation of [rounds] tool rounds, each with [outputChars] characters of output. */
    private suspend fun play(folder: SurvivalContextFolder, llm: LlmClient, rounds: Int, outputChars: Int): List<AgentEvent.ContextFolded> {
        val turns = mutableListOf<Turn>(Turn.User("Why is the shop slow?"))
        val events = mutableListOf<AgentEvent.ContextFolded>()
        folder.maybeFold(turns, llm)?.let { events += it }
        repeat(rounds) { i ->
            turns += call(i)
            turns += result("nginx.service failed: worker killed at 97% memory on :8080 " + "x".repeat(outputChars))
            folder.maybeFold(turns, llm)?.let { events += it }
            // A tool call is never separated from its result.
            assertTrue(turns.first() is Turn.User)
            turns.forEachIndexed { index, turn -> if (turn is Turn.ToolResults) assertIs<Turn.Model>(turns[index - 1]) }
        }
        return events
    }

    @Test
    fun shortInvestigationsAreNeverFolded() = runTest {
        // The size of the live Groq run on web-01: about 80 tokens of tool output per call.
        val llm = Summariser("summary")
        val events = play(SurvivalContextFolder(), llm, rounds = 9, outputChars = 250)
        assertTrue(events.isEmpty())
        assertEquals(0, llm.calls)
    }

    @Test
    fun aSummaryThatDoesNotShrinkIsDiscarded() = runTest {
        val memory = InMemoryFoldMemory()
        val folder = SurvivalContextFolder(memory)
        val turns = mutableListOf<Turn>(Turn.User("q"))
        val llm = Summariser("z".repeat(200_000))
        folder.maybeFold(turns, llm)
        val events = mutableListOf<AgentEvent.ContextFolded>()
        repeat(8) { i ->
            turns += call(i)
            turns += result("x".repeat(24_000))
            folder.maybeFold(turns, llm)?.let { events += it }
        }
        assertTrue(events.isNotEmpty())
        assertTrue(events.all { it.turnsFolded == 0 })
        assertEquals(17, turns.size)
        assertTrue(memory.compression!! < 1.0)
    }

    @Test
    fun heavyToolOutputIsFoldedAndFactsSurvive() = runTest {
        val memory = InMemoryFoldMemory()
        val llm = Summariser("The web worker ran out of memory.")
        val folder = SurvivalContextFolder(memory)
        val turns = mutableListOf<Turn>(Turn.User("Why is the shop slow?"))
        folder.maybeFold(turns, llm)
        var fold: AgentEvent.ContextFolded? = null
        for (i in 0 until 8) {
            turns += call(i)
            turns += result("nginx.service failed: worker killed at 97% memory on :8080\n" + "x".repeat(24_000))
            fold = folder.maybeFold(turns, llm) ?: fold
        }
        assertNotNull(fold)
        assertEquals(TokenUsage(700, 120), fold.usage)
        val summary = (turns.first() as Turn.User).text
        assertTrue("nginx.service" in summary && "97%" in summary && ":8080" in summary, summary)
        assertNotNull(memory.compression)
        assertTrue(memory.openLength > 0)
        folder.reset()
        assertEquals(listOf(9), memory.pastLengths())
        assertEquals(0, memory.openLength)
    }

    @Test
    fun aFoldDoesNotRestartTheHorizon() = runTest {
        val llm = Summariser("summary")
        val folder = SurvivalContextFolder()
        // 40 rounds: past the 30-call horizon only the verbatim window stays unfolded.
        val turns = mutableListOf<Turn>(Turn.User("q"))
        folder.maybeFold(turns, llm)
        repeat(40) { i ->
            turns += call(i)
            turns += result("y".repeat(2_000))
            folder.maybeFold(turns, llm)
        }
        assertTrue(turns.size <= 1 + 2 * SurvivalContextFolder.AGENT_COSTS.window, "kept ${turns.size} turns")
    }

    @Test
    fun verbatimFactsOnlyListsWhatTheSummaryDropped() {
        val source = "TOOL read_logs:\nphp8.3-fpm.service: Failed with result 'oom-kill'.\ncpu 92%"
        val missing = VerbatimFacts.missing(source, "php8.3-fpm.service was killed")
        assertTrue("php8.3-fpm.service" !in missing)
        assertTrue("92%" in missing)
        assertTrue(missing.any { "oom-kill" in it })
        assertNull(VerbatimFacts.missing("", "x").firstOrNull())
    }
}
