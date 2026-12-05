package io.github.camalzadeh.waggle.domain.guard.fold

import kotlin.math.max

/**
 * Result of pricing one whole conversation under a fold strategy.
 *
 * @property totalTokens Tokens billed for all screenings and fold calls.
 * @property foldCalls Number of summarisation calls.
 * @property turnsFolded Turns moved into the record in total; `-1` when not tracked ([FoldReplay.oracle]).
 */
data class ReplayRun(
    val totalTokens: Double,
    val foldCalls: Int,
    val turnsFolded: Int,
)

/**
 * Prices a finished conversation under different fold strategies, using the replay arithmetic of
 * Jamalov (2026), *When to Summarise: Survival-Discounted Fold Timing for Multi-Turn LLM
 * Guardrails*, doi:10.5281/zenodo.24845443, Section 6.3. Waggle uses it to show how many tokens
 * the adaptive policy saved compared with the simpler strategies.
 */
object FoldReplay {

    /** Full history: every turn screened verbatim, never folded. */
    fun history(turnTokens: List<Double>, costs: FoldCosts = FoldCosts()): ReplayRun {
        var tokens = 0.0
        for (t in 1..turnTokens.size) tokens += screenCost(turnTokens, t, 0, costs)
        return ReplayRun(tokens, 0, 0)
    }

    /** Fixed window: everything older than the last [FoldCosts.window] turns is folded every turn. */
    fun fixed(turnTokens: List<Double>, costs: FoldCosts = FoldCosts()): ReplayRun =
        replay(turnTokens, costs) { t, _ -> max(0, t - costs.window) }

    /** Adaptive: [FoldPlanner.plan] decides the fold point on every turn. */
    fun adaptive(
        turnTokens: List<Double>,
        costs: FoldCosts = FoldCosts(),
        survival: SurvivalCurve = SurvivalCurve.burstGpt(),
        hazard: (turnsSoFar: List<Double>) -> Double = { 1.0 },
    ): ReplayRun = replay(turnTokens, costs) { t, folded ->
        val soFar = turnTokens.subList(0, t)
        FoldPlanner.plan(soFar, folded, costs, survival, hazard(soFar)).foldThrough
    }

    /**
     * Offline optimum that knows every turn and where the conversation ends; a lower bound for
     * any online strategy with the same feasibility rules.
     */
    fun oracle(turnTokens: List<Double>, costs: FoldCosts = FoldCosts()): ReplayRun {
        var best = linkedMapOf(0 to Pair(0.0, 0))
        for (t in 1..turnTokens.size) {
            val next = LinkedHashMap<Int, Pair<Double, Int>>()
            for ((k, state) in best) {
                val (cost0, calls) = state
                val latest = max(k, t - costs.window)
                for (p in k..latest) {
                    var cost = cost0 + screenCost(turnTokens, t, p, costs)
                    var callCount = calls
                    if (p > k) {
                        cost += foldCost(turnTokens, k, p, costs)
                        callCount += 1
                    }
                    if (cost < (next[p]?.first ?: Double.POSITIVE_INFINITY)) next[p] = Pair(cost, callCount)
                }
            }
            best = next
        }
        val (cost, calls) = best.values.minByOrNull { it.first } ?: Pair(0.0, 0)
        return ReplayRun(cost, calls, -1)
    }

    private inline fun replay(
        turnTokens: List<Double>,
        costs: FoldCosts,
        foldPoint: (turn: Int, folded: Int) -> Int,
    ): ReplayRun {
        var tokens = 0.0
        var folded = 0
        var calls = 0
        var turnsFolded = 0
        for (t in 1..turnTokens.size) {
            val p = foldPoint(t, folded)
            tokens += screenCost(turnTokens, t, p, costs)
            if (p > folded) {
                tokens += foldCost(turnTokens, folded, p, costs)
                calls += 1
                turnsFolded += p - folded
            }
            folded = p
        }
        return ReplayRun(tokens, calls, turnsFolded)
    }

    private fun sum(tokens: List<Double>, from: Int, to: Int): Double {
        var total = 0.0
        for (i in from until minOf(to, tokens.size)) total += tokens[i]
        return total
    }

    private fun screenCost(tokens: List<Double>, turn: Int, folded: Int, costs: FoldCosts): Double =
        costs.base + costs.record(folded, sum(tokens, 0, folded)) + sum(tokens, folded, turn)

    private fun foldCost(tokens: List<Double>, from: Int, to: Int, costs: FoldCosts): Double =
        costs.foldCall + costs.record(from, sum(tokens, 0, from)) + sum(tokens, from, to)
}
