package io.github.camalzadeh.waggle.domain.guard.fold

import kotlin.math.max
import kotlin.math.pow

/**
 * A conversation-length survival curve `S(s)`: the probability that a conversation reaches
 * its `s`-th message, for `s = 1..MAX_TURNS + 1`. Index 0 is unused and always 0.
 *
 * The fold planner discounts every future cost by this curve, so it is the main input that
 * decides whether summarising now pays off.
 *
 * Source: Jamalov (2026), *When to Summarise: Survival-Discounted Fold Timing for Multi-Turn LLM
 * Guardrails*, doi:10.5281/zenodo.24845443, Sections 5 and 6.2.
 */
class SurvivalCurve private constructor(private val values: DoubleArray) {

    /** `S(s)`; [s] must be in `0..MAX_TURNS + 1`. */
    operator fun get(s: Int): Double = values[s]

    /** Copy of the curve, index 0 included. */
    fun toList(): List<Double> = values.toList()

    /** `R(s) = sum_{j=s+1}^{MAX_TURNS} S(j) / S(s)`: expected number of messages still to come. */
    fun expectedRemaining(s: Int): Double {
        var sum = 0.0
        for (j in s + 1..MAX_TURNS) sum += values[j]
        return sum / values[s]
    }

    companion object {
        /** Horizon `T`: the longest conversation the planner models. */
        const val MAX_TURNS: Int = 30

        /** Number of entries in every curve (`0..MAX_TURNS + 1`). */
        const val SIZE: Int = MAX_TURNS + 2

        /**
         * `S(s)` counted on 55 295 BurstGPT v2.0 conversations (paper, Section 6.2), rounded to
         * four decimals exactly as shipped. Index 0 unused.
         */
        private val BURST_GPT = doubleArrayOf(
            0.0000,
            1.0000, 0.6491, 0.4446, 0.3240, 0.2473,
            0.1957, 0.1583, 0.1300, 0.1093, 0.0915,
            0.0785, 0.0678, 0.0591, 0.0514, 0.0456,
            0.0407, 0.0359, 0.0317, 0.0288, 0.0259,
            0.0238, 0.0219, 0.0196, 0.0179, 0.0166,
            0.0151, 0.0137, 0.0125, 0.0115, 0.0107,
            0.0100,
        )

        private val burstGptCurve = SurvivalCurve(BURST_GPT)

        /** The population curve fitted on BurstGPT; the planner's default prior. */
        fun burstGpt(): SurvivalCurve = burstGptCurve

        /** The earlier ShareGPT log-logistic fit with `b = 1`: `S(s) = a / (s - 1 + a)`. */
        fun shareGpt(a: Double = 2.65): SurvivalCurve {
            val curve = DoubleArray(SIZE) { s -> a / (s - 1 + a) }
            curve[0] = 0.0
            return SurvivalCurve(curve)
        }

        /** Log-logistic family `S(s) = 1 / (1 + ((s - 1) / a)^b)`. */
        fun logLogistic(a: Double, b: Double): SurvivalCurve {
            val curve = DoubleArray(SIZE)
            curve[1] = 1.0
            for (s in 2 until SIZE) curve[s] = 1.0 / (1.0 + ((s - 1) / a).pow(b))
            return SurvivalCurve(curve)
        }

        /**
         * Certain up to [horizon] messages, impossible afterwards. Models a hard step limit,
         * such as an agent's maximum number of tool-calling iterations.
         */
        fun step(horizon: Int): SurvivalCurve {
            val curve = DoubleArray(SIZE)
            for (s in 1..minOf(horizon, SIZE - 1)) curve[s] = 1.0
            return SurvivalCurve(curve)
        }

        /**
         * A per-user curve built from that user's [pastLengths], pulled toward [prior] by
         * [priorWeight] pseudo-counts. Returns [prior] when there is no history.
         */
        fun blend(
            pastLengths: List<Int>,
            priorWeight: Double,
            prior: SurvivalCurve = burstGpt(),
        ): SurvivalCurve {
            if (pastLengths.isEmpty()) return prior
            val weight = max(0.0, priorWeight)
            val curve = DoubleArray(SIZE)
            for (s in 1 until SIZE) {
                val reached = pastLengths.count { it >= s }
                curve[s] = (reached + weight * prior[s]) / (pastLengths.size + weight)
            }
            return SurvivalCurve(curve)
        }

        /** Wraps raw values; [values] must have exactly [SIZE] entries. */
        fun of(values: DoubleArray): SurvivalCurve {
            require(values.size == SIZE) { "A survival curve needs $SIZE entries, got ${values.size}" }
            return SurvivalCurve(values.copyOf())
        }
    }
}
