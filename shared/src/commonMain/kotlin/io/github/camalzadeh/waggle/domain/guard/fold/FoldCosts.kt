package io.github.camalzadeh.waggle.domain.guard.fold

import kotlin.math.min

/**
 * Token cost constants of a guarded conversation. Defaults are the development constants of
 * Jamalov (2026), *When to Summarise: Survival-Discounted Fold Timing for Multi-Turn LLM
 * Guardrails*, doi:10.5281/zenodo.24845443, Section 6.
 *
 * @property base `B`: tokens of the classifier prompt paid on every screening.
 * @property foldCall `C`: fixed tokens of one summarisation ("fold") call.
 * @property window `W`: most recent turns that always stay verbatim and can never be folded.
 * @property charsPerToken Characters per token used to convert message lengths.
 * @property seedRatio Compression ratio used to model the size of the summary record.
 * @property capChars Upper bound of the summary record, in characters.
 */
data class FoldCosts(
    val base: Double = 2021.0,
    val foldCall: Double = 1280.0,
    val window: Int = 3,
    val charsPerToken: Double = 3.70,
    val seedRatio: Double = 10.3,
    val capChars: Double = 4000.0,
) {
    /** Record cap in tokens. */
    val capTokens: Double get() = capChars / charsPerToken

    /**
     * Modelled size of the summary record after folding the first [foldPoint] turns, which
     * together hold [foldedTokens] tokens: `min(cap, folded / ratio)`, or 0 before any fold.
     */
    fun record(foldPoint: Int, foldedTokens: Double): Double =
        if (foldPoint <= 0) 0.0 else min(capTokens, foldedTokens / seedRatio)
}
