package io.github.camalzadeh.waggle.domain.guard.fold

import io.github.camalzadeh.waggle.domain.guard.fold.SurvivalCurve.Companion.MAX_TURNS
import kotlin.math.max
import kotlin.math.min

/**
 * Size of the summary record after folding the first `foldPoint` turns, which hold
 * `foldedTokens` tokens.
 */
typealias RecordModel = (foldPoint: Int, foldedTokens: Double) -> Double

/**
 * Path-dependent record size: the record after a fold, given the record before it, the new fold
 * point, the tokens of all folded turns and the tokens folded by this call alone.
 */
typealias RecordAfterFold = (before: Double, foldPoint: Int, foldedTotal: Double, foldedNew: Double) -> Double

/**
 * The fold decision for the current turn.
 *
 * @property foldThrough Number of turns that should be in the summary record after this turn.
 * @property heldAt Number of turns already folded before this turn (the watermark).
 * @property chosen Expected tokens of the chosen plan, or `NaN` when no decision was computed.
 * @property holding Expected tokens of the cheapest plan that does not fold on this turn.
 * @property never Expected tokens if the guardrail never folds again.
 * @property byOpening Expected tokens for every feasible fold point on this turn.
 */
data class FoldDecision(
    val foldThrough: Int,
    val heldAt: Int,
    val chosen: Double = Double.NaN,
    val holding: Double = Double.NaN,
    val never: Double = Double.NaN,
    val byOpening: Map<Int, Double> = emptyMap(),
) {
    /** True when the plan summarises at least one more turn now. */
    val folds: Boolean get() = foldThrough > heldAt
}

/**
 * Survival-discounted, finite-horizon fold planner, re-solved on every turn.
 *
 * Each screening re-bills the unfolded history; each fold is a paid summarisation call. The
 * planner chooses, at the current turn, how far to fold so that the expected total over the rest
 * of the conversation is minimal, where every future turn is weighted by the probability that
 * the conversation lives that long.
 *
 * Port of the reference implementation of Jamalov (2026), *When to Summarise: Survival-Discounted
 * Fold Timing for Multi-Turn LLM Guardrails*, doi:10.5281/zenodo.24845443, Section 4.
 */
object FoldPlanner {

    /** Future turns are priced at the mean size of this many most recent turns. */
    const val SIZE_LOOKBACK: Int = 3

    /**
     * Backward dynamic programme over states `(turn, watermark)`. Exact whenever the record size
     * depends only on the cut, which is the deployed configuration.
     *
     * @param turnTokens Token count of every turn so far, oldest first.
     * @param folded Turns already folded into the record.
     * @param hazard Extra per-turn continuation factor in `0..1` applied on top of [survival].
     * @param record Record size model; defaults to [FoldCosts.record].
     * @param screenWeightNext Weight the screening after turn `s` by `S(s + 1)` (the later
     *   correction D1 of the deployed code). `false` reproduces the paper's reference cases.
     */
    fun plan(
        turnTokens: List<Double>,
        folded: Int,
        costs: FoldCosts = FoldCosts(),
        survival: SurvivalCurve = SurvivalCurve.burstGpt(),
        hazard: Double = 1.0,
        record: RecordModel = costs::record,
        screenWeightNext: Boolean = false,
    ): FoldDecision {
        val completed = turnTokens.size
        if (completed <= costs.window || completed > MAX_TURNS) return FoldDecision(folded, folded)

        val prefix = prefixSums(projectTurns(turnTokens))
        val w = reachWeights(completed, survival, hazard)
        val ws = screenWeights(w, screenWeightNext)
        val recordAt = DoubleArray(MAX_TURNS + 1) { k -> record(k, prefix[k]) }

        val s = completed
        val latest = max(folded, s - costs.window)
        val next = valueFrom(completed + 1, folded, prefix, recordAt, w, ws, costs)

        val byOpening = LinkedHashMap<Int, Double>()
        var best = folded
        var bestTotal = Double.POSITIVE_INFINITY
        for (c in folded..latest) {
            val screen = costs.base + recordAt[c] + (prefix[s] - prefix[c])
            val fold = if (c > folded) costs.foldCall + recordAt[folded] + (prefix[c] - prefix[folded]) else 0.0
            val total = ws[s] * screen + w[s] * fold + next[c]
            byOpening[c] = total
            if (total < bestTotal) {
                bestTotal = total
                best = c
            }
        }
        var never = 0.0
        for (t in completed..MAX_TURNS) {
            never += ws[t] * (costs.base + recordAt[folded] + prefix[t] - prefix[folded])
        }
        return FoldDecision(
            foldThrough = best,
            heldAt = folded,
            chosen = bestTotal,
            holding = byOpening.getValue(folded),
            never = never,
            byOpening = byOpening,
        )
    }

    /**
     * Forward label-setting pass with per-opening Pareto fronts over (cost, record), as shipped.
     * Slower than [plan] but also handles a path-dependent record through [recordAfterFold];
     * exact when that function is monotone in the record before the fold.
     *
     * @return The fold point for the current turn.
     */
    fun planLabels(
        turnTokens: List<Double>,
        folded: Int,
        costs: FoldCosts = FoldCosts(),
        survival: SurvivalCurve = SurvivalCurve.burstGpt(),
        hazard: Double = 1.0,
        record: RecordModel = costs::record,
        recordAfterFold: RecordAfterFold? = null,
        screenWeightNext: Boolean = false,
    ): Int {
        val completed = turnTokens.size
        if (completed <= costs.window || completed > MAX_TURNS) return folded

        val prefix = prefixSums(projectTurns(turnTokens))
        val w = reachWeights(completed, survival, hazard)
        val ws = screenWeights(w, screenWeightNext)
        val afterFold: RecordAfterFold = recordAfterFold ?: { _, c, total, _ -> record(c, total) }

        val labels = HashMap<Int, MutableList<Label>>()
        fun key(s: Int, k: Int) = s * (MAX_TURNS + 2) + k
        fun admit(s: Int, k: Int, candidate: Label) {
            val front = labels.getOrPut(key(s, k)) { mutableListOf() }
            for (i in front.indices.reversed()) {
                val held = front[i]
                if (held.first != candidate.first) continue
                if (held.cost <= candidate.cost && held.record <= candidate.record) return
                if (candidate.cost <= held.cost && candidate.record <= held.record) front.removeAt(i)
            }
            front.add(candidate)
        }

        labels[key(completed, folded)] = mutableListOf(Label(0.0, record(folded, prefix[folded]), NO_OPENING))
        for (s in completed..MAX_TURNS) {
            for (k in folded..MAX_TURNS) {
                val here = labels[key(s, k)] ?: continue
                if (here.isEmpty()) continue
                val latest = max(k, s - costs.window)
                for (label in here.toList()) {
                    for (c in k..latest) {
                        val newRecord = if (c > k) {
                            afterFold(label.record, c, prefix[c], prefix[c] - prefix[k])
                        } else {
                            label.record
                        }
                        var x = ws[s] * (costs.base + newRecord + (prefix[s] - prefix[c]))
                        if (c > k) x += w[s] * (costs.foldCall + label.record + (prefix[c] - prefix[k]))
                        val first = if (label.first == NO_OPENING) c else label.first
                        admit(s + 1, c, Label(label.cost + x, newRecord, first))
                    }
                }
            }
        }

        var bestCost = Double.POSITIVE_INFINITY
        var bestFirst = folded
        for (k in folded..MAX_TURNS) {
            for (label in labels[key(MAX_TURNS + 1, k)].orEmpty()) {
                val f = if (label.first == NO_OPENING) folded else label.first
                if (label.cost < bestCost || (label.cost == bestCost && f < bestFirst)) {
                    bestCost = label.cost
                    bestFirst = f
                }
            }
        }
        return bestFirst
    }

    private const val NO_OPENING = -1

    private data class Label(val cost: Double, val record: Double, val first: Int)

    /** `V[k]`: cheapest weighted cost of turns `s0..T` from watermark `k` (0 past the horizon). */
    private fun valueFrom(
        s0: Int,
        folded: Int,
        prefix: DoubleArray,
        recordAt: DoubleArray,
        w: DoubleArray,
        ws: DoubleArray,
        costs: FoldCosts,
    ): DoubleArray {
        var v = DoubleArray(MAX_TURNS + 2)
        for (s in MAX_TURNS downTo s0) {
            val vs = DoubleArray(MAX_TURNS + 2) { Double.POSITIVE_INFINITY }
            for (k in folded..MAX_TURNS) {
                val latest = max(k, s - costs.window)
                var best = Double.POSITIVE_INFINITY
                for (c in k..latest) {
                    val screen = costs.base + recordAt[c] + (prefix[s] - prefix[c])
                    val fold = if (c > k) costs.foldCall + recordAt[k] + (prefix[c] - prefix[k]) else 0.0
                    best = min(best, ws[s] * screen + w[s] * fold + v[c])
                }
                vs[k] = best
            }
            v = vs
        }
        return v
    }
}

/** Observed turn sizes padded to the horizon with the mean of the last [FoldPlanner.SIZE_LOOKBACK]. */
internal fun projectTurns(observed: List<Double>): DoubleArray {
    val tokens = DoubleArray(MAX_TURNS)
    val known = min(observed.size, MAX_TURNS)
    for (i in 0 until known) tokens[i] = observed[i]
    if (known > 0) {
        val lo = max(0, known - FoldPlanner.SIZE_LOOKBACK)
        var sum = 0.0
        for (i in lo until known) sum += observed[i]
        val mean = sum / (known - lo)
        for (i in known until MAX_TURNS) tokens[i] = mean
    }
    return tokens
}

/** `P[j]`: tokens of turns `1..j`, for `j = 0..MAX_TURNS`. */
internal fun prefixSums(tokens: DoubleArray): DoubleArray {
    val prefix = DoubleArray(tokens.size + 1)
    for (i in tokens.indices) prefix[i + 1] = prefix[i] + tokens[i]
    return prefix
}

/** Absolute probability of reaching each turn from the current one, `w[completed] = 1`. */
internal fun reachWeights(completed: Int, survival: SurvivalCurve, hazard: Double): DoubleArray {
    val w = DoubleArray(MAX_TURNS + 2)
    w[completed] = 1.0
    val h = hazard.coerceIn(0.0, 1.0)
    for (s in completed..MAX_TURNS) {
        val reach = if (s < MAX_TURNS && survival[s] > 0) survival[s + 1] / survival[s] * h else 0.0
        w[s + 1] = w[s] * reach
    }
    return w
}

private fun screenWeights(w: DoubleArray, next: Boolean): DoubleArray {
    if (!next) return w
    val out = DoubleArray(w.size)
    for (i in 0 until w.size - 1) out[i] = w[i + 1]
    return out
}
