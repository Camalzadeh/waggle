package com.jamalzadeh.waggle.data.llm

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNull
import kotlin.test.assertTrue

class RateLimitTest {

    @Test
    fun readsTheRetryAfterHeaderFirst() {
        assertEquals(7_000L, RateLimit.waitMillis("7", "try again in 30s"))
    }

    @Test
    fun readsGroqStyleWaits() {
        val groq = "Rate limit reached for model on tokens per minute (TPM): Limit 8000. Please try again in 3.75s."
        assertEquals(3_750L, RateLimit.waitMillis(null, groq))
        assertEquals(450L, RateLimit.waitMillis(null, "Please try again in 450ms."))
    }

    @Test
    fun aDailyLimitIsTooLongToWaitFor() {
        val wait = RateLimit.waitMillis(null, "Please try again in 7m12.5s.")
        assertEquals(432_500L, wait)
        assertTrue(wait!! > RateLimit.MAX_WAIT_MILLIS)
    }

    @Test
    fun readsGeminiStyleWaits() {
        assertEquals(37_200L, RateLimit.waitMillis(null, "Quota exceeded. Please retry in 37.2s."))
    }

    @Test
    fun noHintMeansNoKnownWait() {
        assertNull(RateLimit.waitMillis(null, "Too many requests"))
    }
}
