package org.bigblackowl.debttracker.ui.screens.authgate

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import org.bigblackowl.debttracker.core.i18n.resolveStrings
import org.bigblackowl.debttracker.core.security.AppLockPinStore
import org.bigblackowl.debttracker.core.security.BiometricAuthenticator
import org.bigblackowl.debttracker.core.security.BiometricResult
import org.bigblackowl.debttracker.core.settings.AppSettings
import org.bigblackowl.debttracker.domain.security.PinLockoutPolicy
import kotlin.time.Clock
import kotlin.time.Duration
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds

/**
 * PIN/biometric unlock check (spec §6, item 2) — verification lives here, [AuthGateScreen] only renders state.
 *
 * Failure handling is deliberate: a biometric that errors / is cancelled / is no longer available
 * must NEVER strand the user. If a PIN is set we stay on (or drop to) the PIN pad; otherwise we keep
 * showing "try biometry again". Biometry is only ever launched on an explicit intent
 * ([AuthGateIntent.Started] once, or [AuthGateIntent.RetryBiometric]) — never re-fired by recomposition.
 *
 * Wrong PINs are counted persistently and lock PIN entry per [PinLockoutPolicy]; biometry stays
 * available during a lockout and a successful unlock of either kind resets the counter.
 */
class AuthGateViewModel(
    private val settings: AppSettings,
    private val pinStore: AppLockPinStore,
    private val clock: Clock = Clock.System,
) : ViewModel() {

    private val _state = MutableStateFlow(
        AuthGateState(mode = if (settings.biometricEnabled && !pinStore.isPinSet) UnlockMode.BIOMETRIC else UnlockMode.PIN)
    )
    val state: StateFlow<AuthGateState> = _state.asStateFlow()

    private val effectsChannel = Channel<AuthGateEffect>()
    val effects = effectsChannel.receiveAsFlow()

    private var started = false
    private var lockoutTicker: Job? = null

    init {
        // A lockout survives app restarts — resume its countdown.
        if (remainingLockout() > Duration.ZERO) startLockoutTicker()
    }

    fun onIntent(intent: AuthGateIntent) {
        when (intent) {
            is AuthGateIntent.Started -> {
                if (started) return
                started = true
                if (settings.biometricEnabled) runBiometric(intent.authenticator)
            }

            is AuthGateIntent.RetryBiometric -> runBiometric(intent.authenticator)

            AuthGateIntent.SwitchToPin ->
                _state.update { it.copy(mode = UnlockMode.PIN, error = null, biometricDismissed = false) }

            is AuthGateIntent.PinEntered -> tryUnlockWithPin(intent.pin)
        }
    }

    private fun runBiometric(authenticator: BiometricAuthenticator) {
        if (_state.value.biometricRunning) return
        viewModelScope.launch {
            // With a PIN set, the system prompt simply overlays the PIN pad (Koncierge-style
            // auto-request); without one, the biometric-only screen is shown.
            _state.update {
                it.copy(
                    mode = if (pinStore.isPinSet) UnlockMode.PIN else UnlockMode.BIOMETRIC,
                    biometricRunning = true,
                    biometricDismissed = false,
                )
            }
            val strings = resolveStrings(settings.locale)
            val result = authenticator.authenticate(strings.authGate.title, strings.authGate.biometricUnlockReason)
            _state.update { it.copy(biometricRunning = false) }
            when {
                result == BiometricResult.SUCCESS -> unlock()
                // No biometric hardware / not recognised / lockout / cancelled — the PIN pad if a
                // PIN exists, otherwise keep offering a retry.
                pinStore.isPinSet -> _state.update { it.copy(mode = UnlockMode.PIN) }
                else -> _state.update { it.copy(biometricDismissed = true) }
            }
        }
    }

    private fun tryUnlockWithPin(pin: String) {
        if (pin.isEmpty() || _state.value.verifying || remainingLockout() > Duration.ZERO) return
        _state.update { it.copy(verifying = true, error = null) }
        viewModelScope.launch {
            val ok = pinStore.verify(pin)
            _state.update { it.copy(verifying = false) }
            if (ok) {
                unlock()
                return@launch
            }
            val failed = settings.pinFailedAttempts + 1
            settings.pinFailedAttempts = failed
            val lockout = PinLockoutPolicy.lockoutAfter(failed)
            if (lockout > Duration.ZERO) {
                settings.pinLockedUntilEpochMs = clock.now().toEpochMilliseconds() + lockout.inWholeMilliseconds
                startLockoutTicker()
            } else {
                val strings = resolveStrings(settings.locale).authGate
                val left = PinLockoutPolicy.attemptsLeft(failed)
                _state.update { it.copy(error = "${strings.wrongPin}. ${strings.attemptsLeft(left)}") }
            }
        }
    }

    private suspend fun unlock() {
        settings.resetPinFailures()
        lockoutTicker?.cancel()
        _state.update { it.copy(lockoutRemaining = null, error = null) }
        effectsChannel.send(AuthGateEffect.Unlocked)
    }

    private fun remainingLockout(): Duration =
        (settings.pinLockedUntilEpochMs - clock.now().toEpochMilliseconds()).milliseconds.coerceAtLeast(Duration.ZERO)

    private fun startLockoutTicker() {
        lockoutTicker?.cancel()
        lockoutTicker = viewModelScope.launch {
            while (true) {
                val remaining = remainingLockout()
                if (remaining <= Duration.ZERO) break
                val strings = resolveStrings(settings.locale).authGate
                _state.update {
                    it.copy(lockoutRemaining = remaining, error = strings.lockedOut(formatCountdown(remaining)))
                }
                delay(remaining.coerceAtMost(1.seconds))
            }
            _state.update { it.copy(lockoutRemaining = null, error = null) }
        }
    }
}

/** `m:ss`, rounded up so the countdown never shows 0:00 while still locked. */
internal fun formatCountdown(remaining: Duration): String {
    val totalSeconds = (remaining.inWholeMilliseconds + 999) / 1000
    val minutes = totalSeconds / 60
    val seconds = totalSeconds % 60
    return "$minutes:${seconds.toString().padStart(2, '0')}"
}
