package io.github.camalzadeh.waggle.domain.agent

import io.github.camalzadeh.waggle.domain.guard.fold.FoldCosts
import io.github.camalzadeh.waggle.domain.guard.fold.FoldPlanner
import io.github.camalzadeh.waggle.domain.guard.fold.SurvivalCurve
import io.github.camalzadeh.waggle.domain.llm.LlmClient
import io.github.camalzadeh.waggle.domain.llm.LlmException
import io.github.camalzadeh.waggle.domain.llm.LlmRequest
import io.github.camalzadeh.waggle.domain.llm.TokenUsage
import io.github.camalzadeh.waggle.domain.llm.Turn

/** Decides when the agent's own context is summarised. */
interface ContextFolder {
    suspend fun maybeFold(turns: MutableList<Turn>, llm: LlmClient): AgentEvent.ContextFolded?
    fun recordUsage(usage: TokenUsage) = Unit
    fun reset()
}

/**
 * Applies the survival-discounted fold planner to the agent's own conversation.
 *
 * This extends the paper from guard histories to agent contexts: every model call re-sends the
 * whole context (tool output is large), and a summary is one paid call. The survival curve is
 * learned from this user's own past investigations, starting from a prior bounded by the
 * agent's step limit. Exact facts are protected by the summary prompt, which must keep numbers,
 * unit names, PIDs and error lines verbatim.
 */
class SurvivalContextFolder(
    private val costs: FoldCosts = FoldCosts(base = 1600.0, foldCall = 900.0, window = 4, charsPerToken = 4.0),
    private val prior: SurvivalCurve = SurvivalCurve.step(SurvivalCurve.MAX_TURNS),
) : ContextFolder {

    private val sizes = mutableListOf<Double>()
    private var folded = 0
    private var hasRecord = false
    private val pastLengths = mutableListOf<Int>()

    override suspend fun maybeFold(turns: MutableList<Turn>, llm: LlmClient): AgentEvent.ContextFolded? {
        val offset = if (hasRecord) 1 else 0
        val known = folded + (turns.size - offset)
        while (sizes.size < known) sizes += turns[sizes.size - folded + offset].estimatedTokens

        val open = sizes.drop(folded)
        val foldThrough = if (open.size > SurvivalCurve.MAX_TURNS) {
            open.size - costs.window
        } else {
            val survival = if (pastLengths.isEmpty()) prior else SurvivalCurve.blend(pastLengths, PRIOR_WEIGHT, prior)
            FoldPlanner.plan(open, 0, costs, survival).foldThrough
        }
        if (foldThrough <= 0) return null

        var cut = foldThrough + offset
        while (cut > offset && cut < turns.size && turns[cut] is Turn.ToolResults) cut--
        if (cut <= offset) return null

        val toFold = turns.subList(0, cut).toList()
        val before = toFold.sumOf { it.estimatedTokens }.toInt()
        val summary = summarise(toFold, llm) ?: return null
        repeat(cut) { turns.removeAt(0) }
        turns.add(0, Turn.User("Summary of the investigation so far (earlier turns were folded):\n$summary"))
        folded += cut - offset
        hasRecord = true
        return AgentEvent.ContextFolded(cut - offset, before, (summary.length / costs.charsPerToken).toInt())
    }

    private suspend fun summarise(turns: List<Turn>, llm: LlmClient): String? {
        val transcript = turns.joinToString("\n") { turn ->
            when (turn) {
                is Turn.User -> "USER: ${turn.text}"
                is Turn.Model -> "AGENT: ${turn.text.orEmpty()} ${turn.calls.joinToString { "${it.name}(${it.args})" }}"
                is Turn.ToolResults -> turn.results.joinToString("\n") { "TOOL ${it.name}:\n${it.output}" }
            }
        }
        return try {
            llm.generate(
                LlmRequest(
                    system = "Summarise this server investigation for the agent that will continue it. Keep every exact " +
                        "number, unit/container name, PID, port and error line verbatim. Drop routine output. At most 20 bullet lines.",
                    turns = listOf(Turn.User(transcript)),
                    temperature = 0.0,
                ),
            ).text
        } catch (e: LlmException) {
            null
        }
    }

    override fun reset() {
        if (sizes.isNotEmpty()) pastLengths += sizes.size.coerceAtMost(SurvivalCurve.MAX_TURNS)
        sizes.clear()
        folded = 0
        hasRecord = false
    }

    private companion object {
        const val PRIOR_WEIGHT = 5.0
    }
}

/** Never folds; used in demo mode where there is no model to summarise with. */
object NoFolding : ContextFolder {
    override suspend fun maybeFold(turns: MutableList<Turn>, llm: LlmClient): AgentEvent.ContextFolded? = null
    override fun reset() = Unit
}
