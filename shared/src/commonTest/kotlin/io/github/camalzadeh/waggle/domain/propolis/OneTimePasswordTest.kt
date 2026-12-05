package io.github.camalzadeh.waggle.domain.propolis

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class OneTimePasswordTest {
    private val rfcSecret = "12345678901234567890".encodeToByteArray()

    @Test
    fun hotpMatchesRfc4226AppendixD() {
        val expected = listOf(
            "755224", "287082", "359152", "969429", "338314",
            "254676", "287922", "162583", "399871", "520489",
        )
        val hotp = Hotp(rfcSecret)
        expected.forEachIndexed { counter, code ->
            assertEquals(code, hotp.code(counter.toLong()), "counter $counter")
        }
    }

    @Test
    fun totpMatchesRfc6238AppendixBSha1() {
        val expected = mapOf(
            59L to "94287082",
            1_111_111_109L to "07081804",
            1_111_111_111L to "14050471",
            1_234_567_890L to "89005924",
            2_000_000_000L to "69279037",
            20_000_000_000L to "65353130",
        )
        val totp = Totp(rfcSecret, digits = 8)
        for ((time, code) in expected) {
            assertEquals(code, totp.code(time), "time $time")
        }
    }

    @Test
    fun verifyAcceptsCodesWithinWindow() {
        val totp = Totp(rfcSecret)
        val now = 1_234_567_890L
        assertTrue(totp.verify(totp.code(now), now))
        assertTrue(totp.verify(totp.code(now - 30), now))
        assertTrue(totp.verify(totp.code(now + 30), now))
    }

    @Test
    fun verifyRejectsCodesOutsideWindow() {
        val totp = Totp(rfcSecret)
        val now = 1_234_567_890L
        assertFalse(totp.verify(totp.code(now - 60), now))
        assertFalse(totp.verify(totp.code(now + 60), now))
        assertFalse(totp.verify(totp.code(now - 30), now, window = 0))
    }

    @Test
    fun verifyRejectsMalformedCodes() {
        val totp = Totp(rfcSecret)
        val now = 1_234_567_890L
        val valid = totp.code(now)
        assertFalse(totp.verify(valid.dropLast(1), now))
        assertFalse(totp.verify(valid + "0", now))
        assertFalse(totp.verify("12a456", now))
        assertFalse(totp.verify("", now))
        assertNull(totp.matchingStep("-12345", now))
    }

    @Test
    fun verifyToleratesSurroundingWhitespace() {
        val totp = Totp(rfcSecret)
        val now = 1_234_567_890L
        assertTrue(totp.verify(" ${totp.code(now)}\n", now))
    }

    @Test
    fun rejectsInvalidConfiguration() {
        assertFailsWith<IllegalArgumentException> { Totp(ByteArray(0)) }
        assertFailsWith<IllegalArgumentException> { Totp(rfcSecret, digits = 5) }
        assertFailsWith<IllegalArgumentException> { Totp(rfcSecret, periodSeconds = 0) }
    }
}
