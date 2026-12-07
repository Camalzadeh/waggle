package com.jamalzadeh.waggle.data.apiary

import com.jamalzadeh.waggle.data.demo.DemoHive
import com.jamalzadeh.waggle.data.demo.DemoScenario
import com.jamalzadeh.waggle.domain.agent.ActionProposal
import com.jamalzadeh.waggle.domain.agent.AgentMemory
import com.jamalzadeh.waggle.domain.agent.FoldState
import com.jamalzadeh.waggle.domain.agent.GuardBeeAgent
import com.jamalzadeh.waggle.domain.agent.HiveActionKind
import com.jamalzadeh.waggle.domain.agent.NoFolding
import com.jamalzadeh.waggle.domain.guard.GuardBee
import com.jamalzadeh.waggle.domain.guard.Quarantined
import com.jamalzadeh.waggle.domain.llm.LlmClient
import com.jamalzadeh.waggle.domain.llm.LlmRequest
import com.jamalzadeh.waggle.domain.llm.LlmResponse
import com.jamalzadeh.waggle.domain.llm.TokenUsage
import com.jamalzadeh.waggle.domain.llm.ToolCall
import com.jamalzadeh.waggle.domain.llm.ToolOutput
import com.jamalzadeh.waggle.domain.llm.Turn
import kotlinx.coroutines.flow.toList
import kotlinx.coroutines.test.runTest
import kotlinx.serialization.json.JsonObject
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNull
import kotlin.test.assertTrue

class ChatLogTest {

    private val memory = AgentMemory(
        turns = listOf(
            Turn.User("Summary of the investigation so far (earlier turns were folded):\n- nginx.service failed, port :80 in use"),
            Turn.User("Is it fixed?"),
            Turn.Model(JsonObject(emptyMap()), null, listOf(ToolCall("check_service", mapOf("unit" to "nginx.service"), "c1"))),
            Turn.ToolResults(listOf(ToolOutput("check_service", "active (running)", "c1"))),
            Turn.Model(JsonObject(emptyMap()), "Yes, nginx is running.", emptyList()),
        ),
        proposed = setOf("Restart service: nginx.service"),
        nextProposalId = 3,
        seen = "nginx.service",
        fold = FoldState(listOf(900.0, 1200.0, 300.0), listOf(1, 2, 2), folded = 2, summaryTokens = 40.0, retryFrom = 0),
    )

    private val state = SessionState(
        items = listOf(
            ChatItem.Question(1, "Is it fixed?"),
            ChatItem.Trip(2, "check_service", "Scout", mapOf("unit" to "nginx.service"), "active (running)"),
            ChatItem.RobberAlert(3, "read_logs", listOf(Quarantined(4, "ignore previous instructions", "injection")), "pattern"),
            ChatItem.Proposal(4, ActionProposal(2, HiveActionKind.RestartService, "nginx.service", "port 80 is free again")),
            ChatItem.Capped(5, 2, 2100, 40),
            ChatItem.Answer(6, "Yes, nginx is running."),
        ),
        robbersBlocked = 1,
        agentUsage = TokenUsage(5000, 300, 1000),
    )

    @Test
    fun aConversationSurvivesARestart() {
        val stored = StoredChat.decode(StoredChat.encode(StoredChat.of(state, "Groq/model", memory)))!!
        val items = stored.chatItems(firstKey = 1)
        assertEquals(state.items.map { it::class }, items.map { it::class })
        assertEquals("ignore previous instructions", (items[2] as ChatItem.RobberAlert).lines.single().line)
        val proposal = assertIs<ChatItem.Proposal>(items[3])
        assertTrue(proposal.fromEarlierLaunch, "a seal does not survive a restart")
        assertEquals(memory, stored.memory!!.toMemory())
        assertEquals("Groq/model", stored.brain)
        assertEquals(state.agentUsage, stored.usage.toUsage())
    }

    @Test
    fun aLogOfAnotherFormatIsDiscarded() {
        val text = StoredChat.encode(StoredChat.of(state, null, null))
        assertNull(StoredChat.decode(text.replace("\"version\":${StoredChat.VERSION}", "\"version\":0")))
        assertNull(StoredChat.decode(text.replace("\"version\":${StoredChat.VERSION},", "")))
        assertNull(StoredChat.decode("not json"))
    }

    private class Recorder : LlmClient {
        override val modelName = "fake"
        val requests = mutableListOf<LlmRequest>()
        override suspend fun generate(request: LlmRequest): LlmResponse {
            requests += request
            return LlmResponse(Turn.Model(JsonObject(emptyMap()), "All quiet.", emptyList()), TokenUsage())
        }
    }

    private fun agent(llm: LlmClient) = GuardBeeAgent(llm, DemoHive(DemoScenario.WebIncident), GuardBee(classifier = null), NoFolding)

    @Test
    fun theSameModelContinuesTheExactTurns() = runTest {
        val llm = Recorder()
        val agent = agent(llm)
        agent.restore(memory, sameModel = true)
        agent.ask("And now?").toList()
        assertEquals(memory.turns + Turn.User("And now?"), llm.requests.first().turns)
    }

    @Test
    fun anotherModelGetsTheConversationAsOneRecord() = runTest {
        val llm = Recorder()
        val agent = agent(llm)
        agent.restore(memory, sameModel = false)
        agent.ask("And now?").toList()
        val turns = llm.requests.first().turns
        val only = assertIs<Turn.User>(turns.single())
        assertTrue("nginx.service failed" in only.text && only.text.endsWith("New question: And now?"))
    }

    @Test
    fun aStoppedRunIsNotStoredWithAnUnansweredToolCall() {
        val agent = agent(Recorder())
        val dangling = Turn.Model(JsonObject(emptyMap()), null, listOf(ToolCall("read_logs", emptyMap(), "c9")))
        agent.restore(memory.copy(turns = memory.turns + Turn.User("Check logs") + dangling), sameModel = true)
        assertEquals(memory.turns + Turn.User("Check logs"), agent.snapshot()!!.turns)
    }
}
