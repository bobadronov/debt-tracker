package org.bigblackowl.debttracker.ui.screens.auth

import com.russhwolf.settings.MapSettings
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.bigblackowl.debttracker.core.auth.SocialProvider
import org.bigblackowl.debttracker.core.auth.SocialSignInOutcome
import org.bigblackowl.debttracker.core.settings.AppSettings
import org.bigblackowl.debttracker.domain.repository.AuthRepository
import org.bigblackowl.debttracker.domain.repository.RestoreCredentialGateway
import org.bigblackowl.debttracker.domain.repository.RestoreSessionResult
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertNotNull
import kotlin.test.assertNull
import kotlin.test.assertTrue

/**
 * Social sign-in gating/outcome reduction and the code-based password reset. The KMPAuth flows
 * themselves are composables owned by the Screen — here they're simulated by
 * [AuthIntent.SocialSignInFinished]. `locale = "en"` keeps `resolveStrings` off Compose's Locale.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class AuthViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeTest fun setUp() = Dispatchers.setMain(dispatcher)
    @AfterTest fun tearDown() = Dispatchers.resetMain()

    private class FakeRestoreGateway : RestoreCredentialGateway {
        override val isActive = false
        override suspend fun registerForCurrentSession() {}
        override suspend fun tryRestoreSession() = RestoreSessionResult.UNSUPPORTED
        override suspend fun clear() {}
    }

    private class FakeAuthRepository : AuthRepository {
        override val isAuthenticated = MutableStateFlow(false)
        override val currentUserId: String? = null
        override val email = MutableStateFlow<String?>(null)
        override val displayName = MutableStateFlow<String?>(null)
        override val phone = MutableStateFlow<String?>(null)
        override val avatarUrl = MutableStateFlow<String?>(null)
        var resetCodesSent = 0
        var resetResult: Result<Unit> = Result.success(Unit)
        var lastReset: Triple<String, String, String>? = null
        override suspend fun signUp(email: String, password: String) = Result.success(Unit)
        override suspend fun signIn(email: String, password: String) = Result.success(Unit)
        override suspend fun sendPasswordResetCode(email: String): Result<Unit> { resetCodesSent++; return Result.success(Unit) }
        override suspend fun resetPasswordWithCode(email: String, code: String, newPassword: String): Result<Unit> {
            lastReset = Triple(email, code, newPassword)
            return resetResult
        }
        override suspend fun signOut() {}
        override suspend fun updateAvatar(bytes: ByteArray, fileExtension: String) = Result.success("")
        override suspend fun updateProfile(displayName: String, phone: String?) = Result.success(Unit)
    }

    private val repo = FakeAuthRepository()

    private fun viewModel() =
        AuthViewModel(repo, AppSettings(MapSettings()).apply { locale = "en" }, FakeRestoreGateway())

    @Test
    fun `social sign-in shows its spinner synchronously and asks the screen to launch`() = runTest(dispatcher) {
        val vm = viewModel()
        val effects = mutableListOf<AuthEffect>()
        val collector = launch { vm.effects.collect { effects += it } }

        vm.onIntent(AuthIntent.SocialSignIn(SocialProvider.GITHUB))
        assertEquals(SocialProvider.GITHUB, vm.state.value.socialLoading) // no scheduler advance needed
        testScheduler.advanceUntilIdle()

        assertEquals(listOf<AuthEffect>(AuthEffect.LaunchSocialSignIn(SocialProvider.GITHUB)), effects)
        collector.cancel()
    }

    @Test
    fun `a second tap while a flow is running is ignored`() = runTest(dispatcher) {
        val vm = viewModel()
        val effects = mutableListOf<AuthEffect>()
        val collector = launch { vm.effects.collect { effects += it } }

        vm.onIntent(AuthIntent.SocialSignIn(SocialProvider.GOOGLE))
        vm.onIntent(AuthIntent.SocialSignIn(SocialProvider.GITHUB))
        testScheduler.advanceUntilIdle()

        assertEquals(SocialProvider.GOOGLE, vm.state.value.socialLoading)
        assertEquals(1, effects.size)
        collector.cancel()
    }

    @Test
    fun `cancelled just clears the spinner`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(AuthIntent.SocialSignIn(SocialProvider.GOOGLE))
        vm.onIntent(AuthIntent.SocialSignInFinished(SocialProvider.GOOGLE, SocialSignInOutcome.Cancelled))
        testScheduler.advanceUntilIdle()

        assertNull(vm.state.value.socialLoading)
        assertNull(vm.state.value.socialError)
    }

    @Test
    fun `failure clears the spinner and shows an error`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(AuthIntent.SocialSignIn(SocialProvider.GITHUB))
        vm.onIntent(AuthIntent.SocialSignInFinished(SocialProvider.GITHUB, SocialSignInOutcome.Failure("boom")))
        testScheduler.advanceUntilIdle()

        assertNull(vm.state.value.socialLoading)
        assertNotNull(vm.state.value.socialError)
    }

    @Test
    fun `success leaves the screen once the session is up`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(AuthIntent.SocialSignIn(SocialProvider.GOOGLE))
        testScheduler.advanceUntilIdle()
        vm.effects.first() // drain LaunchSocialSignIn

        repo.isAuthenticated.value = true
        vm.onIntent(AuthIntent.SocialSignInFinished(SocialProvider.GOOGLE, SocialSignInOutcome.Success))
        assertEquals(AuthEffect.Success, vm.effects.first())
        assertNull(vm.state.value.socialLoading)
    }

    @Test
    fun `returning to the app from an abandoned browser flow clears the spinner`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(AuthIntent.SocialSignIn(SocialProvider.GITHUB))
        vm.onIntent(AuthIntent.AppResumed)
        testScheduler.advanceTimeBy(1_000)
        assertEquals(SocialProvider.GITHUB, vm.state.value.socialLoading) // still within the grace period
        testScheduler.advanceUntilIdle()
        assertNull(vm.state.value.socialLoading)
    }

    @Test
    fun `password reset rejects an invalid email without calling the backend`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(AuthIntent.OpenPasswordReset)
        vm.onIntent(AuthIntent.ResetEmailChanged("not-an-email"))
        vm.onIntent(AuthIntent.SendResetCode)
        testScheduler.advanceUntilIdle()

        assertEquals(0, repo.resetCodesSent)
        assertNotNull(vm.state.value.passwordReset?.error)
    }

    @Test
    fun `password reset sends a code, then verifies it with the new password`() = runTest(dispatcher) {
        val vm = viewModel()
        vm.onIntent(AuthIntent.EmailChanged(" user@example.com "))
        vm.onIntent(AuthIntent.OpenPasswordReset)
        assertEquals("user@example.com", vm.state.value.passwordReset?.email) // prefilled from the form

        vm.onIntent(AuthIntent.SendResetCode)
        testScheduler.advanceUntilIdle()
        assertEquals(1, repo.resetCodesSent)
        assertTrue(vm.state.value.passwordReset!!.codeSent)

        vm.onIntent(AuthIntent.ResetCodeChanged("12 34-56"))
        vm.onIntent(AuthIntent.ResetNewPasswordChanged("new-strong-password"))
        vm.onIntent(AuthIntent.ConfirmPasswordReset)
        assertEquals(AuthEffect.Success, vm.effects.first())

        assertEquals(Triple("user@example.com", "123456", "new-strong-password"), repo.lastReset)
        assertNull(vm.state.value.passwordReset)
    }

    @Test
    fun `a wrong reset code keeps the dialog open with an error`() = runTest(dispatcher) {
        repo.resetResult = Result.failure(IllegalStateException("otp_expired"))
        val vm = viewModel()
        vm.onIntent(AuthIntent.EmailChanged("user@example.com"))
        vm.onIntent(AuthIntent.OpenPasswordReset)
        vm.onIntent(AuthIntent.SendResetCode)
        testScheduler.advanceUntilIdle()
        vm.onIntent(AuthIntent.ResetCodeChanged("000000"))
        vm.onIntent(AuthIntent.ResetNewPasswordChanged("new-strong-password"))
        vm.onIntent(AuthIntent.ConfirmPasswordReset)
        testScheduler.advanceUntilIdle()

        val reset = assertNotNull(vm.state.value.passwordReset)
        assertNotNull(reset.error)
        assertEquals(false, reset.isLoading)
    }
}
