package com.jamalzadeh.waggle.domain.propolis

/**
 * Approves dangerous actions with a one-time code.
 *
 * - Each accepted code can be used only once: after a code from a time step is accepted,
 *   codes from that step and any earlier step are rejected, so an intercepted code cannot be
 *   replayed. The last accepted step is handed to [onAccepted] so it can survive a restart.
 * - After [MAX_FAILURES] wrong codes in a row the gate closes for [LOCK_SECONDS], so six digits
 *   cannot be guessed by trying them all.
 *
 * The gate is not thread-safe; call [approve] from a single coroutine or dispatcher.
 *
 * @param clock returns the current time in Unix epoch seconds.
 */
class ApprovalGate(
    private val totp: Totp,
    private val clock: () -> Long,
    private val window: Int = 1,
    initialLastStep: Long = Long.MIN_VALUE,
    private val onAccepted: (Long) -> Unit = {},
) {
    private var lastAcceptedStep: Long = initialLastStep
    private var failures = 0
    private var lockedUntil = 0L

    /** Seconds until codes are accepted again after too many wrong ones; 0 when the gate is open. */
    fun lockedForSeconds(): Long = (lockedUntil - clock()).coerceAtLeast(0)

    /**
     * Returns `true` and consumes [code] if it is valid now and has not been used before.
     */
    fun approve(code: String): Boolean {
        if (lockedForSeconds() > 0) return false
        val step = totp.matchingStep(code, clock(), window)
        if (step == null || step <= lastAcceptedStep) {
            failures++
            if (failures >= MAX_FAILURES) {
                failures = 0
                lockedUntil = clock() + LOCK_SECONDS
            }
            return false
        }
        failures = 0
        lastAcceptedStep = step
        onAccepted(step)
        return true
    }

    companion object {
        const val MAX_FAILURES = 5
        const val LOCK_SECONDS = 30L
    }
}
