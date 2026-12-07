package com.jamalzadeh.waggle.domain.propolis

import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue

class ApprovalGateTest {
    private val totp = Totp("12345678901234567890".encodeToByteArray())
    private var now = 1_234_567_890L
    private val gate = ApprovalGate(totp, clock = { now })

    @Test
    fun acceptsValidCodeOnce() {
        val code = totp.code(now)
        assertTrue(gate.approve(code))
        assertFalse(gate.approve(code), "the same code must not be accepted twice")
    }

    @Test
    fun rejectsOlderStepAfterNewerWasAccepted() {
        val older = totp.code(now - 30)
        assertTrue(gate.approve(totp.code(now)))
        assertFalse(gate.approve(older))
    }

    @Test
    fun acceptsCodeFromNextStep() {
        assertTrue(gate.approve(totp.code(now)))
        now += 30
        assertTrue(gate.approve(totp.code(now)))
    }

    @Test
    fun rejectsWrongCode() {
        val wrong = ((totp.code(now).toInt() + 1) % 1_000_000).toString().padStart(6, '0')
        assertFalse(gate.approve(wrong))
        assertTrue(gate.approve(totp.code(now)), "a failed attempt must not block a valid code")
    }

    @Test
    fun fiveWrongCodesCloseTheGateForAWhile() {
        val wrong = ((totp.code(now).toInt() + 1) % 1_000_000).toString().padStart(6, '0')
        repeat(ApprovalGate.MAX_FAILURES) { assertFalse(gate.approve(wrong)) }
        assertTrue(gate.lockedForSeconds() > 0)
        assertFalse(gate.approve(totp.code(now)), "even the right code waits while the gate is closed")
        now += ApprovalGate.LOCK_SECONDS
        assertTrue(gate.approve(totp.code(now)))
    }

    @Test
    fun aUsedCodeStaysUsedAfterARestart() {
        var saved = Long.MIN_VALUE
        val first = ApprovalGate(totp, clock = { now }, onAccepted = { saved = it })
        val code = totp.code(now)
        assertTrue(first.approve(code))
        val afterRestart = ApprovalGate(totp, clock = { now }, initialLastStep = saved)
        assertFalse(afterRestart.approve(code))
    }
}
