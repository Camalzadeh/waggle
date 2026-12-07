package com.jamalzadeh.waggle.domain.agent

import com.jamalzadeh.waggle.domain.guard.fold.FoldCosts
import com.jamalzadeh.waggle.domain.guard.fold.FoldPlanner
import com.jamalzadeh.waggle.domain.guard.fold.SurvivalCurve
import com.jamalzadeh.waggle.domain.llm.LlmClient
import com.jamalzadeh.waggle.domain.llm.LlmException
import com.jamalzadeh.waggle.domain.llm.LlmRequest
import com.jamalzadeh.waggle.domain.llm.TokenUsage
import com.jamalzadeh.waggle.domain.llm.Turn
import kotlin.math.min

/** Decides when the agent's own context is summarised. */
interface ContextFolder {
    suspend fun maybeFold(turns: MutableList<Turn>, llm: LlmClient): AgentEvent.ContextFolded?
    fun recordUsage(usage: TokenUsage) = Unit
    fun reset()

    /** The fold state worth keeping between launches, or `null` if there is none. */
    fun snapshot(): FoldState? = null
    fun restore(state: FoldState) = Unit
}

/**
 * What the paper persists between turns: the watermark ([folded] rounds are in the record) and,
 * for the planner, the size of every round so far, so positions stay absolute after a restart.
 */
data class FoldState(
    val rounds: List<Double>,
    val roundTurns: List<Int>,
    val folded: Int,
    val summaryTokens: Double,
    val retryFrom: Int,
)

/** What the folder learns about this beekeeper, kept between launches. */
interface FoldMemory {
    /** Model calls per finished conversation, newest last. */
    fun pastLengths(): List<Int>
    fun addLength(rounds: Int)

    /** Takes back a length counted earlier: that conversation was reopened and is not finished after all. */
    fun removeLength(rounds: Int)

    /** Length of the conversation that is open now. It is stored with the chat, so a restart continues it. */
    var openLength: Int

    /** Measured compression of earlier folds (folded tokens / summary tokens), or `null`. */
    var compression: Double?
}

class InMemoryFoldMemory : FoldMemory {
    private val lengths = mutableListOf<Int>()
    override fun pastLengths(): List<Int> = lengths.toList()
    override fun addLength(rounds: Int) {
        lengths += rounds
    }
    override fun removeLength(rounds: Int) {
        lengths.lastIndexOf(rounds).takeIf { it >= 0 }?.let(lengths::removeAt)
    }
    override var openLength: Int = 0
    override var compression: Double? = null
}

/**
 * Applies the survival-discounted fold planner of the paper to the agent's own conversation.
 *
 * The planner's unit is one *screening*. For the agent that is one model call, so a "round" here
 * is everything added to the context between two model calls: the question, or the model's tool
 * calls together with their results. Rounds are never split, so a tool call is never separated
 * from its result.
 *
 * - **Survival:** how many more model calls a conversation will make. It starts from a
 *   log-logistic prior with a median of five calls and is pulled toward this beekeeper's own
 *   past conversations, which are remembered between launches.
 * - **Record size:** the size of the summary is measured: the current summary is used as it is,
 *   and future ones are modelled with the compression observed in earlier folds.
 * - **Positions are absolute:** after a fold the planner still knows how far the conversation is,
 *   so the horizon does not restart.
 * - **Facts survive:** after the model summarises, every unit name, percentage, port and error
 *   line it dropped is appended to the summary verbatim.
 */
class SurvivalContextFolder(
    private val memory: FoldMemory = InMemoryFoldMemory(),
    private val costs: FoldCosts = AGENT_COSTS,
    private val prior: SurvivalCurve = SurvivalCurve.logLogistic(a = 4.0, b = 2.0),
) : ContextFolder {

    private val rounds = mutableListOf<Double>()
    private val roundTurns = mutableListOf<Int>()
    private var folded = 0
    private var summaryTokens = 0.0
    private var retryFrom = 0

    override suspend fun maybeFold(turns: MutableList<Turn>, llm: LlmClient): AgentEvent.ContextFolded? {
        val offset = if (folded > 0) 1 else 0
        val accounted = offset + roundTurns.drop(folded).sum()
        if (turns.size > accounted) {
            val added = turns.subList(accounted, turns.size)
            rounds += added.sumOf { it.estimatedTokens }
            roundTurns += added.size
        }
        memory.openLength = rounds.size

        if (rounds.size < retryFrom) return null
        val foldThrough = decide()
        if (foldThrough <= folded) return null

        val cut = offset + roundTurns.subList(folded, foldThrough).sum()
        if (cut <= offset || cut > turns.size) return null
        val toFold = turns.subList(0, cut).toList()
        val before = toFold.sumOf { it.estimatedTokens }
        val (summary, usage) = summarise(toFold, llm) ?: return null
        val kept = summary + VerbatimFacts.missing(toFold.joinToString("\n") { it.plainText() }, summary)
            .takeIf { it.isNotEmpty() }
            ?.joinToString("\n", prefix = "\nKept verbatim:\n") { "- $it" }
            .orEmpty()

        val record = Turn.User("Summary of the investigation so far (earlier turns were folded):\n$kept")
        val after = record.estimatedTokens
        if (after > 0) memory.compression = blendRatio(memory.compression, before / after)
        // A summary that barely shrinks the context only loses detail: keep the turns verbatim.
        // The measured ratio is remembered, so the planner stops trying such folds.
        if (after > before * MAX_KEPT_SHARE) {
            retryFrom = rounds.size + costs.window
            return AgentEvent.ContextFolded(0, before.toInt(), before.toInt(), usage)
        }
        repeat(cut) { turns.removeAt(0) }
        turns.add(0, record)
        val count = foldThrough - folded
        folded = foldThrough
        summaryTokens = after
        return AgentEvent.ContextFolded(count, before.toInt(), after.toInt(), usage)
    }

    /** The planner's choice, in absolute rounds. Past its 30-call horizon it keeps the last [FoldCosts.window] rounds. */
    internal fun decide(): Int {
        if (rounds.size > SurvivalCurve.MAX_TURNS) return rounds.size - costs.window
        val past = memory.pastLengths()
        val survival = if (past.isEmpty()) prior else SurvivalCurve.blend(past.takeLast(MAX_HISTORY), PRIOR_WEIGHT, prior)
        val ratio = memory.compression ?: costs.seedRatio
        return FoldPlanner.plan(
            rounds,
            folded,
            costs,
            survival,
            record = { k, tokens ->
                when {
                    k <= 0 -> 0.0
                    k == folded -> summaryTokens
                    else -> min(costs.capTokens, tokens / ratio)
                }
            },
        ).foldThrough
    }

    private suspend fun summarise(turns: List<Turn>, llm: LlmClient): Pair<String, TokenUsage>? {
        val transcript = turns.joinToString("\n") { it.plainText() }
        return try {
            val response = llm.generate(
                LlmRequest(
                    system = "Summarise this server investigation for the agent that will continue it. Keep every exact " +
                        "number, unit/container name, PID, port and error line verbatim. Drop routine output. At most 20 bullet lines.",
                    turns = listOf(Turn.User(transcript)),
                    temperature = 0.0,
                ),
            )
            response.text?.takeIf { it.isNotBlank() }?.let { it to response.usage }
        } catch (e: LlmException) {
            null
        }
    }

    override fun snapshot(): FoldState = FoldState(rounds.toList(), roundTurns.toList(), folded, summaryTokens, retryFrom)

    override fun restore(state: FoldState) {
        if (state.rounds.size != state.roundTurns.size || state.folded > state.rounds.size) return
        rounds.clear()
        rounds += state.rounds
        roundTurns.clear()
        roundTurns += state.roundTurns
        folded = state.folded
        summaryTokens = state.summaryTokens
        retryFrom = state.retryFrom
        memory.openLength = rounds.size
    }

    override fun reset() {
        if (rounds.isNotEmpty()) memory.addLength(rounds.size.coerceAtMost(SurvivalCurve.MAX_TURNS))
        memory.openLength = 0
        rounds.clear()
        roundTurns.clear()
        folded = 0
        summaryTokens = 0.0
        retryFrom = 0
    }

    companion object {
        /**
         * B: system prompt plus twelve tool schemas, re-sent on every call. C: one fold call, which
         * reads the folded turns and writes the summary (about 1,500 tokens for a typical fold). Seed ratio: summaries of tool output shrink it about 3x, until
         * a real fold has been measured.
         */
        val AGENT_COSTS = FoldCosts(base = 1600.0, foldCall = 1500.0, window = 2, charsPerToken = 4.0, seedRatio = 3.0)
        private const val MAX_KEPT_SHARE = 0.7
        private const val PRIOR_WEIGHT = 5.0
        private const val MAX_HISTORY = 200

        private fun blendRatio(old: Double?, new: Double): Double = if (old == null) new else 0.7 * old + 0.3 * new
    }
}

/** Never folds; used in demo mode where there is no model to summarise with. */
object NoFolding : ContextFolder {
    override suspend fun maybeFold(turns: MutableList<Turn>, llm: LlmClient): AgentEvent.ContextFolded? = null
    override fun reset() = Unit
}

private fun Turn.plainText(): String = when (this) {
    is Turn.User -> "USER: $text"
    is Turn.Model -> "AGENT: ${text.orEmpty()} ${calls.joinToString { "${it.name}(${it.args})" }}"
    is Turn.ToolResults -> results.joinToString("\n") { "TOOL ${it.name}:\n${it.output}" }
}

/** Facts a summary must not lose: unit names, percentages, ports and error lines. */
internal object VerbatimFacts {
    private val UNIT = Regex("""\b[A-Za-z0-9@_.-]+\.(service|socket|timer)\b""")
    private val PERCENT = Regex("""\b\d{1,3}(\.\d+)?%""")
    private val PORT = Regex(""":(\d{2,5})\b""")
    private val ERROR_LINE = Regex("""(?i)\b(error|failed|failure|denied|refused|killed|out of memory|emerg|panic)\b""")
    private const val MAX = 12

    fun missing(source: String, summary: String): List<String> {
        val facts = linkedSetOf<String>()
        UNIT.findAll(source).forEach { facts += it.value }
        PERCENT.findAll(source).forEach { facts += it.value }
        PORT.findAll(source).forEach { facts += it.value }
        source.lines().map { it.trim() }.filter { it.length in 12..200 && ERROR_LINE.containsMatchIn(it) && !it.startsWith("USER:") }
            .forEach { facts += it }
        return facts.filter { it !in summary }.take(MAX)
    }
}
