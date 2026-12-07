package com.jamalzadeh.waggle.data.apiary

import com.jamalzadeh.waggle.data.demo.DemoScenario
import com.jamalzadeh.waggle.data.demo.ScriptedBee
import com.jamalzadeh.waggle.data.llm.LlmFactory
import com.jamalzadeh.waggle.data.settings.WaggleSettings
import com.jamalzadeh.waggle.domain.agent.ActionProposal
import com.jamalzadeh.waggle.domain.agent.AgentEvent
import com.jamalzadeh.waggle.domain.agent.AgentMemory
import com.jamalzadeh.waggle.domain.agent.GuardBeeAgent
import com.jamalzadeh.waggle.domain.agent.NoFolding
import com.jamalzadeh.waggle.domain.agent.SurvivalContextFolder
import com.jamalzadeh.waggle.domain.fieldguide.FieldGuide
import com.jamalzadeh.waggle.domain.guard.GuardBee
import com.jamalzadeh.waggle.domain.guard.GuardStats
import com.jamalzadeh.waggle.domain.guard.Quarantined
import com.jamalzadeh.waggle.domain.llm.TokenUsage
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** One line in the Guard Bee conversation. */
sealed interface ChatItem {
    val key: Long

    data class Question(override val key: Long, val text: String) : ChatItem
    data class Trip(
        override val key: Long,
        val tool: String,
        val beeName: String,
        val args: Map<String, String>,
        val output: String? = null,
    ) : ChatItem
    data class RobberAlert(override val key: Long, val source: String, val lines: List<Quarantined>, val layer: String) : ChatItem
    data class Proposal(override val key: Long, val proposal: ActionProposal, val fromEarlierLaunch: Boolean = false) : ChatItem
    data class Capped(override val key: Long, val turns: Int, val tokensBefore: Int, val tokensAfter: Int) : ChatItem
    data class Answer(override val key: Long, val text: String) : ChatItem
    data class Problem(override val key: Long, val text: String) : ChatItem
}

data class SessionState(
    val items: List<ChatItem> = emptyList(),
    val running: Boolean = false,
    val activeForager: String? = null,
    val robbersBlocked: Int = 0,
    val agentUsage: TokenUsage = TokenUsage(),
    val brain: String = "",
    val isScripted: Boolean = false,
)

/**
 * A Guard Bee investigation bound to one hive. The conversation is stored after every question
 * and restored on the next launch (see [StoredChat]).
 */
class BeeSession(
    private val hiveId: String,
    private val apiary: Apiary,
    private val settings: WaggleSettings,
    private val llmFactory: LlmFactory,
    private val scope: CoroutineScope,
) {
    private val _state = MutableStateFlow(SessionState())
    val state: StateFlow<SessionState> = _state.asStateFlow()

    private val _guardStats = MutableStateFlow(GuardStats())
    val guardStats: StateFlow<GuardStats> = _guardStats.asStateFlow()

    private var agent: GuardBeeAgent? = null
    private var guard: GuardBee? = null
    private var builtFor: Any? = null
    private var job: Job? = null
    private var nextKey = 1L

    /** The model's memory from an earlier launch, until the agent that continues it is built. */
    private var storedMemory: AgentMemory? = null
    private var storedBrain: String? = null
    private var builtBrain: String? = null

    init {
        StoredChat.decode(settings.loadChat(hiveId))?.let { chat ->
            val items = chat.chatItems(nextKey)
            nextKey += items.size
            storedMemory = chat.memory?.toMemory()
            storedBrain = chat.brain
            _state.value = SessionState(items = items, robbersBlocked = chat.robbersBlocked, agentUsage = chat.usage.toUsage())
        }
    }

    fun ask(question: String) {
        if (_state.value.running || question.isBlank()) return
        val agent = agentFor() ?: run {
            add(ChatItem.Problem(nextKey++, "Guard Bee needs an AI key for real hives. Add one in the Beekeeper's Kit."))
            return
        }
        add(ChatItem.Question(nextKey++, question.trim()))
        _state.update { it.copy(running = true) }
        persist()
        job = scope.launch {
            try {
                agent.ask(question.trim()).collect { handle(it) }
            } finally {
                _state.update { it.copy(running = false, activeForager = null) }
                persist()
            }
        }
    }

    fun stop() {
        job?.cancel()
    }

    fun reset() {
        stop()
        agent?.reset()
        guard?.reset()
        storedMemory = null
        _state.value = SessionState(brain = _state.value.brain, isScripted = _state.value.isScripted)
        settings.saveChat(hiveId, null)
    }

    /** Stores the conversation. A recorded demo bee has no model memory worth keeping. */
    private fun persist() {
        val memory = if (_state.value.isScripted) null else agent?.snapshot() ?: storedMemory
        val writtenBy = if (agent != null && !_state.value.isScripted) builtBrain else storedBrain
        settings.saveChat(hiveId, StoredChat.encode(StoredChat.of(_state.value, writtenBy, memory)))
    }

    private fun brainKey(): String = settings.ai.value.let { "${it.provider.name}/${it.model}" }

    private fun handle(event: AgentEvent) {
        when (event) {
            is AgentEvent.Thinking -> Unit
            is AgentEvent.ForagerOut -> {
                add(ChatItem.Trip(nextKey++, event.tool, FieldGuide.foragerName(event.tool), event.args))
                _state.update { it.copy(activeForager = FieldGuide.foragerName(event.tool)) }
            }
            is AgentEvent.ForagerBack -> _state.update { state ->
                val index = state.items.indexOfLast { it is ChatItem.Trip && it.tool == event.tool && it.output == null }
                val items = if (index < 0) {
                    state.items
                } else {
                    state.items.toMutableList().also { list ->
                        list[index] = (list[index] as ChatItem.Trip).copy(output = event.output)
                    }
                }
                state.copy(items = items, activeForager = null)
            }
            is AgentEvent.IntruderBlocked -> {
                add(ChatItem.RobberAlert(nextKey++, FieldGuide.foragerName(event.source), event.lines, event.layer))
                _state.update { it.copy(robbersBlocked = it.robbersBlocked + event.lines.size) }
            }
            is AgentEvent.Proposed -> {
                apiary.propose(hiveId, event.proposal)
                add(ChatItem.Proposal(nextKey++, event.proposal))
            }
            is AgentEvent.ContextFolded -> if (event.turnsFolded > 0) add(ChatItem.Capped(nextKey++, event.turnsFolded, event.tokensBefore, event.tokensAfter))
            is AgentEvent.Answer -> add(ChatItem.Answer(nextKey++, event.text))
            is AgentEvent.Failed -> add(ChatItem.Problem(nextKey++, event.message))
            is AgentEvent.Usage -> _state.update { it.copy(agentUsage = event.agent) }
        }
    }

    private fun agentFor(): GuardBeeAgent? {
        val ai = settings.ai.value
        val hive = apiary.connection(hiveId) ?: return null
        val key = ai to hive
        if (agent != null && builtFor == key) return agent
        // A new model or a reconnected hive continues the same conversation.
        if (!_state.value.isScripted) agent?.snapshot()?.let { storedMemory = it; storedBrain = builtBrain }
        val state = apiary.state(hiveId)
        val realLlm = llmFactory.agent(ai)
        val llm = realLlm ?: if (state?.isDemo == true) ScriptedBee(state.scenario ?: DemoScenario.WebIncident) else return null
        val newGuard = GuardBee(classifier = llmFactory.guard(ai))
        scope.launch { newGuard.stats.collect { _guardStats.value = it } }
        guard = newGuard
        agent = GuardBeeAgent(
            llm = llm,
            hive = hive,
            guard = newGuard,
            folder = if (realLlm != null) SurvivalContextFolder(settings.foldMemory) else NoFolding,
        )
        builtFor = key
        builtBrain = brainKey()
        val memory = storedMemory
        if (realLlm != null && memory != null) {
            agent?.restore(memory, sameModel = storedBrain == brainKey())
            storedMemory = null
        }
        _state.update { it.copy(brain = if (realLlm != null) "${ai.provider.title} · ${ai.model}" else "Demo bee (recorded)", isScripted = realLlm == null) }
        return agent
    }

    private fun add(item: ChatItem) = _state.update { it.copy(items = it.items + item) }
}

/** Keeps one [BeeSession] per hive for the lifetime of the app. */
class BeeSessions(
    private val apiary: Apiary,
    private val settings: WaggleSettings,
    private val llmFactory: LlmFactory,
    private val scope: CoroutineScope,
) {
    private val sessions = mutableMapOf<String, BeeSession>()

    fun forHive(id: String): BeeSession = sessions.getOrPut(id) { BeeSession(id, apiary, settings, llmFactory, scope) }
}
