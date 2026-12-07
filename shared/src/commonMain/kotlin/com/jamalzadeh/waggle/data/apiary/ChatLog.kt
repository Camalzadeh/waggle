package com.jamalzadeh.waggle.data.apiary

import com.jamalzadeh.waggle.domain.agent.ActionProposal
import com.jamalzadeh.waggle.domain.agent.AgentMemory
import com.jamalzadeh.waggle.domain.agent.FoldState
import com.jamalzadeh.waggle.domain.agent.HiveActionKind
import com.jamalzadeh.waggle.domain.guard.Quarantined
import com.jamalzadeh.waggle.domain.llm.TokenUsage
import com.jamalzadeh.waggle.domain.llm.ToolCall
import com.jamalzadeh.waggle.domain.llm.ToolOutput
import com.jamalzadeh.waggle.domain.llm.Turn
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonObject

/**
 * One hive's conversation as it is stored between launches. It has two parts, kept apart as in
 * the paper's memory design:
 *
 * - **items**: the conversation as the beekeeper saw it, verbatim, including blocked lines
 *   (the audit log). It is shown again but never sent to the model.
 * - **memory**: what the model sees: the record (the summary of folded turns, if any), the
 *   watermark (rounds already folded) and the turns after it, verbatim.
 *
 * A log written in another [version] is discarded, so an old record is never read with new rules.
 */
@Serializable
data class StoredChat(
    /** Always written (it has no default), so a log without it is never taken for the current format. */
    val version: Int,
    val items: List<StoredItem> = emptyList(),
    val robbersBlocked: Int = 0,
    val usage: StoredUsage = StoredUsage(),
    /** Provider and model that wrote [memory]; its raw model turns can only be replayed to the same one. */
    val brain: String? = null,
    val memory: StoredMemory? = null,
) {
    companion object {
        const val VERSION = 1

        /** The log keeps the newest items only; the model's memory is bounded by folding. */
        const val MAX_ITEMS = 300
        private const val MAX_OUTPUT_CHARS = 6000

        private val json = Json {
            ignoreUnknownKeys = true
            encodeDefaults = false
        }

        fun decode(text: String?): StoredChat? = text?.let {
            runCatching { json.decodeFromString(serializer(), it) }.getOrNull()?.takeIf { chat -> chat.version == VERSION }
        }

        fun encode(chat: StoredChat): String = json.encodeToString(serializer(), chat)

        fun of(state: SessionState, brain: String?, memory: AgentMemory?): StoredChat = StoredChat(
            version = VERSION,
            items = state.items.takeLast(MAX_ITEMS).map { it.stored() },
            robbersBlocked = state.robbersBlocked,
            usage = StoredUsage(state.agentUsage.promptTokens, state.agentUsage.outputTokens, state.agentUsage.cachedTokens),
            brain = brain.takeIf { memory != null },
            memory = memory?.let(StoredMemory::of),
        )

        private fun ChatItem.stored(): StoredItem = when (this) {
            is ChatItem.Question -> StoredItem("question", text = text)

            is ChatItem.Trip -> StoredItem("trip", tool = tool, beeName = beeName, args = args, text = output?.take(MAX_OUTPUT_CHARS))

            is ChatItem.RobberAlert -> StoredItem(
                "robber",
                tool = source,
                layer = layer,
                lines = lines.map { StoredLine(it.lineNumber, it.line, it.reason) },
            )

            is ChatItem.Proposal -> StoredItem(
                "proposal",
                tool = proposal.kind.id,
                target = proposal.target,
                text = proposal.reason,
                number = proposal.id,
            )

            is ChatItem.Capped -> StoredItem("capped", numbers = listOf(turns, tokensBefore, tokensAfter))

            is ChatItem.Answer -> StoredItem("answer", text = text)

            is ChatItem.Problem -> StoredItem("problem", text = text)
        }
    }

    /** The items again, with fresh keys. A restored proposal is history: its seal did not survive the restart. */
    fun chatItems(firstKey: Long): List<ChatItem> = items.mapIndexedNotNull { index, item ->
        val key = firstKey + index
        when (item.kind) {
            "question" -> ChatItem.Question(key, item.text.orEmpty())

            "trip" -> ChatItem.Trip(key, item.tool.orEmpty(), item.beeName.orEmpty(), item.args, item.text)

            "robber" -> ChatItem.RobberAlert(
                key,
                item.tool.orEmpty(),
                item.lines.map { Quarantined(it.number, it.line, it.reason) },
                item.layer.orEmpty(),
            )

            "proposal" -> HiveActionKind.fromId(item.tool.orEmpty())?.let { kind ->
                ChatItem.Proposal(key, ActionProposal(item.number ?: 0, kind, item.target, item.text.orEmpty()), fromEarlierLaunch = true)
            }

            "capped" -> item.numbers.takeIf { it.size == 3 }?.let { ChatItem.Capped(key, it[0], it[1], it[2]) }

            "answer" -> ChatItem.Answer(key, item.text.orEmpty())

            "problem" -> ChatItem.Problem(key, item.text.orEmpty())

            else -> null
        }
    }
}

/** One earlier conversation in a hive's history list. */
@Serializable
data class PastChat(val id: String, val title: String, val date: String, val questions: Int) {
    companion object {
        /** Older conversations beyond this are forgotten, oldest first. */
        const val MAX = 30
        private val json = Json { ignoreUnknownKeys = true }
        private val listSerializer = kotlinx.serialization.builtins.ListSerializer(serializer())

        fun decodeList(text: String?): List<PastChat> = text?.let { runCatching { json.decodeFromString(listSerializer, it) }.getOrNull() }.orEmpty()

        fun encodeList(list: List<PastChat>): String = json.encodeToString(listSerializer, list)
    }
}

@Serializable
data class StoredItem(
    val kind: String,
    val text: String? = null,
    val tool: String? = null,
    val beeName: String? = null,
    val args: Map<String, String> = emptyMap(),
    val target: String? = null,
    val layer: String? = null,
    val number: Long? = null,
    val numbers: List<Int> = emptyList(),
    val lines: List<StoredLine> = emptyList(),
)

@Serializable
data class StoredLine(val number: Int, val line: String, val reason: String)

@Serializable
data class StoredUsage(val prompt: Int = 0, val output: Int = 0, val cached: Int = 0) {
    fun toUsage() = TokenUsage(prompt, output, cached)
}

@Serializable
data class StoredMemory(
    val turns: List<StoredTurn>,
    val proposed: List<String> = emptyList(),
    val nextProposalId: Long = 1,
    val seen: String = "",
    val rounds: List<Double> = emptyList(),
    val roundTurns: List<Int> = emptyList(),
    val folded: Int = 0,
    val summaryTokens: Double = 0.0,
    val retryFrom: Int = 0,
) {
    fun toMemory() = AgentMemory(
        turns = turns.map { it.toTurn() },
        proposed = proposed.toSet(),
        nextProposalId = nextProposalId,
        seen = seen,
        fold = FoldState(rounds, roundTurns, folded, summaryTokens, retryFrom),
    )

    companion object {
        fun of(memory: AgentMemory) = StoredMemory(
            turns = memory.turns.map(StoredTurn::of),
            proposed = memory.proposed.toList(),
            nextProposalId = memory.nextProposalId,
            seen = memory.seen,
            rounds = memory.fold?.rounds.orEmpty(),
            roundTurns = memory.fold?.roundTurns.orEmpty(),
            folded = memory.fold?.folded ?: 0,
            summaryTokens = memory.fold?.summaryTokens ?: 0.0,
            retryFrom = memory.fold?.retryFrom ?: 0,
        )
    }
}

@Serializable
data class StoredTurn(
    val kind: String,
    val text: String? = null,
    val raw: JsonObject? = null,
    val calls: List<StoredCall> = emptyList(),
    val results: List<StoredResult> = emptyList(),
) {
    fun toTurn(): Turn = when (kind) {
        "model" -> Turn.Model(raw ?: JsonObject(emptyMap()), text, calls.map { ToolCall(it.name, it.args, it.id) })
        "results" -> Turn.ToolResults(results.map { ToolOutput(it.name, it.output, it.callId) })
        else -> Turn.User(text.orEmpty())
    }

    companion object {
        fun of(turn: Turn) = when (turn) {
            is Turn.User -> StoredTurn("user", text = turn.text)
            is Turn.Model -> StoredTurn("model", text = turn.text, raw = turn.raw, calls = turn.calls.map { StoredCall(it.name, it.args, it.id) })
            is Turn.ToolResults -> StoredTurn("results", results = turn.results.map { StoredResult(it.name, it.output, it.callId) })
        }
    }
}

@Serializable
data class StoredCall(val name: String, val args: Map<String, String>, val id: String? = null)

@Serializable
data class StoredResult(val name: String, val output: String, val callId: String? = null)
