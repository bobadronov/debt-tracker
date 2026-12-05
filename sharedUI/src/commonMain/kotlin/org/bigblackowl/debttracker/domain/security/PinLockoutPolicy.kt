package org.bigblackowl.debttracker.domain.security

import kotlin.time.Duration
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Duration.Companion.seconds

/**
 * Brute-force guard for the app-lock PIN: the [FREE_ATTEMPTS]-th wrong PIN in a row, and every
 * one after it, locks PIN entry for an exponentially growing time (30s, 1m, 2m, 4m, ...) capped at
 * [MAX_LOCKOUT]. A correct PIN (or biometry) resets the counter. Biometry is never locked by this — the OS
 * enforces its own lockout. Nothing is ever wiped: local-only users have no account to recover from.
 */
object PinLockoutPolicy {
    const val FREE_ATTEMPTS = 5
    private val BASE_LOCKOUT = 30.seconds
    val MAX_LOCKOUT = 30.minutes

    /** How long PIN entry is locked after the [failedAttempts]-th wrong PIN in a row. */
    fun lockoutAfter(failedAttempts: Int): Duration {
        if (failedAttempts < FREE_ATTEMPTS) return Duration.ZERO
        val doublings = (failedAttempts - FREE_ATTEMPTS).coerceAtMost(16)
        return (BASE_LOCKOUT * (1 shl doublings)).coerceAtMost(MAX_LOCKOUT)
    }

    /** Wrong PINs still allowed before the first lockout kicks in (0 once it has). */
    fun attemptsLeft(failedAttempts: Int): Int = (FREE_ATTEMPTS - failedAttempts).coerceAtLeast(0)
}
