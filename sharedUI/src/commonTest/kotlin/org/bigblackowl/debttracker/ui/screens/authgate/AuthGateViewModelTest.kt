package org.bigblackowl.debttracker.ui.screens.authgate

import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.bigblackowl.debttracker.core.security.AppLockPinStore
import org.bigblackowl.debttracker.core.security.BiometricAuthenticator
import org.bigblackowl.debttracker.core.security.BiometricResult
import org.bigblackowl.debttracker.core.settings.AppSettings
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.time.Clock
import kotlin.time.Duration.Companion.seconds
import kotlin.time.Instant

/** PIN verification, persistent lockout and biometric fallback of the AuthGate. */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthGateViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    /** Plain-text PIN store — hashing is covered by the real stores, not the gate's logic. */
    private class FakePinStore(var pin: String? = "1234") : AppLockPinStore {
        override val isPinSet: Boolean get() = pin != null
        override suspend fun store(pin: String) { this.pin = pin }
        override suspend fun verify(pin: String): Boolean = pin == this.pin
        override fun clear() { pin = null }
    }

    /** Wall clock driven by the test scheduler's virtual time. */
    private class SchedulerClock(private val scope: TestScope) : Clock {
        override fun now(): Instant = Instant.fromEpochMilliseconds(1_000_000L + scope.testScheduler.currentTime)
    }

    private class FakeBiometric(var result: BiometricResult) : BiometricAuthenticator {
        var calls = 0
        override suspend fun isAvailable() = true
        override suspend fun authenticate(title: String, subtitle: String?): BiometricResult { calls++; return result }
    }

    private val settings = AppSettings(MapSettings()).apply { locale = "en" }

    private fun TestScope.viewModel(store: AppLockPinStore = FakePinStore()) =
        AuthGateViewModel(settings, store, SchedulerClock(this))

    @Test
    fun `correct PIN unlocks and resets the failure counter`() = runTest(dispatcher) {
        settings.pinFailedAttempts = 3
        val vm = viewModel()

        vm.onIntent(AuthGateIntent.PinEntered("1234"))
        assertEquals(AuthGateEffect.Unlocked, vm.effects.first())
        assertEquals(0, settings.pinFailedAttempts)
    }

    @Test
    fun `wrong PIN counts and shows attempts left`() = runTest(dispatcher) {
        val vm = viewModel()

        vm.onIntent(AuthGateIntent.PinEntered("0000"))
        testScheduler.runCurrent()

        assertEquals(1, settings.pinFailedAttempts)
        assertEquals("Wrong PIN. Attempts left: 4", vm.state.value.error)
        assertNull(vm.state.value.lockoutRemaining)
    }

    @Test
    fun `fifth wrong PIN locks entry, even the right PIN is ignored until it expires`() = runTest(dispatcher) {
        val vm = viewModel()
        repeat(5) {
            vm.onIntent(AuthGateIntent.PinEntered("0000"))
            testScheduler.runCurrent()
        }
        assertEquals(30.seconds, vm.state.value.lockoutRemaining)

        vm.onIntent(AuthGateIntent.PinEntered("1234")) // locked — ignored
        testScheduler.runCurrent()
        assertEquals(5, settings.pinFailedAttempts)
        assertNotNull(vm.state.value.lockoutRemaining)

        testScheduler.advanceTimeBy(31.seconds)
        testScheduler.runCurrent()
        assertNull(vm.state.value.lockoutRemaining)

        vm.onIntent(AuthGateIntent.PinEntered("1234"))
        assertEquals(AuthGateEffect.Unlocked, vm.effects.first())
    }

    @Test
    fun `a lockout survives re-creating the screen`() = runTest(dispatcher) {
        settings.pinFailedAttempts = 5
        settings.pinLockedUntilEpochMs = SchedulerClock(this).now().toEpochMilliseconds() + 20_000
        val vm = viewModel()
        testScheduler.runCurrent()

        assertNotNull(vm.state.value.lockoutRemaining)
        vm.onIntent(AuthGateIntent.PinEntered("1234"))
        testScheduler.runCurrent()
        assertNotNull(vm.state.value.lockoutRemaining)
        testScheduler.advanceTimeBy(21.seconds) // let the ticker finish
    }

    @Test
    fun `biometry still unlocks during a PIN lockout`() = runTest(dispatcher) {
        settings.biometricEnabled = true
        settings.pinFailedAttempts = 5
        settings.pinLockedUntilEpochMs = SchedulerClock(this).now().toEpochMilliseconds() + 30_000
        val vm = viewModel()

        vm.onIntent(AuthGateIntent.Started(FakeBiometric(BiometricResult.SUCCESS)))
        assertEquals(AuthGateEffect.Unlocked, vm.effects.first())
        assertEquals(0, settings.pinFailedAttempts)
        assertEquals(0L, settings.pinLockedUntilEpochMs)
    }

    @Test
    fun `failed biometry falls back to the PIN pad when a PIN exists`() = runTest(dispatcher) {
        settings.biometricEnabled = true
        val vm = viewModel()

        vm.onIntent(AuthGateIntent.Started(FakeBiometric(BiometricResult.CANCELLED)))
        testScheduler.runCurrent()

        assertEquals(UnlockMode.PIN, vm.state.value.mode)
        assertEquals(false, vm.state.value.biometricRunning)
    }

    @Test
    fun `failed biometry without a PIN offers a retry, never a dead end`() = runTest(dispatcher) {
        settings.biometricEnabled = true
        val vm = viewModel(FakePinStore(pin = null))
        assertEquals(UnlockMode.BIOMETRIC, vm.state.value.mode)

        vm.onIntent(AuthGateIntent.Started(FakeBiometric(BiometricResult.ERROR)))
        testScheduler.runCurrent()

        assertEquals(UnlockMode.BIOMETRIC, vm.state.value.mode)
        assertEquals(true, vm.state.value.biometricDismissed)
    }

    @Test
    fun `countdown formats as m-ss, rounded up`() {
        assertEquals("0:30", formatCountdown(30.seconds))
        assertEquals("1:00", formatCountdown(59.5.seconds))
        assertEquals("30:00", formatCountdown(1800.seconds))
    }
}
