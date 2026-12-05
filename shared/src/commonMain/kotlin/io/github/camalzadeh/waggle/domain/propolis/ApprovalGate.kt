package io.github.camalzadeh.waggle.domain.propolis

/**
 * Approves dangerous actions with a one-time code.
 *
 * Each accepted code can be used only once: after a code from a time step is accepted,
 * codes from that step and any earlier step are rejected, so an intercepted code
 * cannot be replayed.
 *
 * The gate is not thread-safe; call [approve] from a single coroutine or dispatcher.
 *
 * @param clock returns the current time in Unix epoch seconds.
 */
class ApprovalGate(
    private val totp: Totp,
    private val clock: () -> Long,
    private val window: Int = 1,
) {
    private var lastAcceptedStep: Long = Long.MIN_VALUE

    /**
     * Returns `true` and consumes [code] if it is valid now and has not been used before.
     */
    fun approve(code: String): Boolean {
        val step = totp.matchingStep(code, clock(), window) ?: return false
        if (step <= lastAcceptedStep) return false
        lastAcceptedStep = step
        return true
    }
}
