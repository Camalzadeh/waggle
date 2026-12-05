package io.github.camalzadeh.waggle.domain.propolis

/**
 * Time-based one-time password generator and verifier (RFC 6238) using HMAC-SHA1,
 * compatible with Google Authenticator and similar apps.
 *
 * @property digits number of decimal digits in each code.
 * @property periodSeconds length of one time step in seconds.
 */
class Totp(
    secret: ByteArray,
    val digits: Int = DEFAULT_DIGITS,
    val periodSeconds: Long = DEFAULT_PERIOD_SECONDS,
) {
    private val hotp = Hotp(secret, digits)

    init {
        require(periodSeconds > 0) { "Period must be positive" }
    }

    /**
     * Returns the time step that contains [epochSeconds].
     */
    fun timeStep(epochSeconds: Long): Long = epochSeconds.floorDiv(periodSeconds)

    /**
     * Returns the code that is valid at [epochSeconds].
     */
    fun code(epochSeconds: Long): String = hotp.code(timeStep(epochSeconds))

    /**
     * Checks [code] against the time step of [epochSeconds] and up to [window] steps
     * before and after it, to tolerate clock drift.
     *
     * Returns `false` for codes with the wrong length or non-digit characters.
     */
    fun verify(code: String, epochSeconds: Long, window: Int = DEFAULT_WINDOW): Boolean =
        matchingStep(code, epochSeconds, window) != null

    /**
     * Returns the time step that [code] belongs to, or `null` if it does not match
     * any step within [window] of [epochSeconds].
     */
    fun matchingStep(code: String, epochSeconds: Long, window: Int = DEFAULT_WINDOW): Long? {
        require(window >= 0) { "Window must not be negative" }
        val candidate = code.trim()
        if (candidate.length != digits || !candidate.all { it in '0'..'9' }) return null
        val current = timeStep(epochSeconds)
        var match: Long? = null
        // Check every step, without stopping early, so timing does not reveal which step matched.
        for (offset in -window..window) {
            val step = current + offset
            if (step >= 0 && constantTimeEquals(hotp.code(step), candidate) && match == null) {
                match = step
            }
        }
        return match
    }

    private fun constantTimeEquals(expected: String, actual: String): Boolean {
        if (expected.length != actual.length) return false
        var difference = 0
        for (index in expected.indices) {
            difference = difference or (expected[index].code xor actual[index].code)
        }
        return difference == 0
    }

    private companion object {
        const val DEFAULT_DIGITS = 6
        const val DEFAULT_PERIOD_SECONDS = 30L
        const val DEFAULT_WINDOW = 1
    }
}
