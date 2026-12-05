package org.bigblackowl.debttracker.domain.security

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

class PinLockoutPolicyTest {

    @Test
    fun `first four wrong PINs are free`() {
        (0..4).forEach { assertEquals(Duration.ZERO, PinLockoutPolicy.lockoutAfter(it)) }
    }

    @Test
    fun `lockout starts at the fifth wrong PIN and doubles`() {
        assertEquals(PinLockoutPolicy.lockoutAfter(5), 30.seconds)
        assertEquals(PinLockoutPolicy.lockoutAfter(6), 1.minutes)
        assertEquals(PinLockoutPolicy.lockoutAfter(7), 2.minutes)
        assertEquals(PinLockoutPolicy.lockoutAfter(8), 4.minutes)
    }

    @Test
    fun `lockout is capped`() {
        assertEquals(PinLockoutPolicy.lockoutAfter(20), PinLockoutPolicy.MAX_LOCKOUT)
        assertEquals(PinLockoutPolicy.lockoutAfter(Int.MAX_VALUE), PinLockoutPolicy.MAX_LOCKOUT)
    }

    @Test
    fun `attempts left counts down to the first lockout`() {
        assertEquals(5, PinLockoutPolicy.attemptsLeft(0))
        assertEquals(1, PinLockoutPolicy.attemptsLeft(4))
        assertEquals(0, PinLockoutPolicy.attemptsLeft(9))
    }
}
