package org.bigblackowl.debttracker.ui.screens.auth

import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import io.github.aakira.napier.Napier
import kotlinx.coroutines.channels.Channel
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.receiveAsFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.bigblackowl.debttracker.core.auth.SocialProvider
import org.bigblackowl.debttracker.core.auth.SocialSignInOutcome
import org.bigblackowl.debttracker.core.i18n.resolveStrings
import org.bigblackowl.debttracker.core.settings.AppSettings
import org.bigblackowl.debttracker.domain.repository.AuthRepository
import org.bigblackowl.debttracker.domain.repository.RestoreCredentialGateway
import org.bigblackowl.debttracker.domain.validation.isStrongEnoughPassword
import org.bigblackowl.debttracker.domain.validation.isValidEmail
import org.bigblackowl.debttracker.domain.validation.isValidFullName
import kotlin.time.Duration.Companion.seconds

/**
 * Reduces [AuthIntent]s into [AuthState], delegating email sign up/in and password reset to
 * [AuthRepository]. Google/GitHub run through KMPAuth's composable sign-in states, which the Screen
 * owns: this VM only gates them ([AuthEffect.LaunchSocialSignIn]) and reduces their outcome.
 */
class AuthViewModel(
    private val authRepository: AuthRepository,
    private val appSettings: AppSettings,
    private val restoreCredentials: RestoreCredentialGateway,
) : ViewModel() {

    private val _state = MutableStateFlow(AuthState())
    val state: StateFlow<AuthState> = _state.asStateFlow()

    private val effectsChannel = Channel<AuthEffect>()
    val effects = effectsChannel.receiveAsFlow()

    private val strings get() = resolveStrings(appSettings.locale)

    fun onIntent(intent: AuthIntent) {
        when (intent) {
            is AuthIntent.EmailChanged -> _state.update { it.copy(email = intent.value, error = null, offerRegistration = false) }
            is AuthIntent.PasswordChanged -> _state.update { it.copy(password = intent.value, error = null, passwordError = null, confirmPasswordError = null, offerRegistration = false) }
            is AuthIntent.ConfirmPasswordChanged -> _state.update { it.copy(confirmPassword = intent.value, confirmPasswordError = null) }
            is AuthIntent.FullNameChanged -> _state.update { it.copy(fullName = intent.value, fullNameError = null) }
            is AuthIntent.PhoneChanged -> _state.update { it.copy(phone = intent.value) }
            is AuthIntent.AvatarPicked -> _state.update { it.copy(avatarPicked = intent.picked) }
            AuthIntent.ToggleMode -> _state.update {
                it.copy(isSignUpMode = !it.isSignUpMode, error = null, socialError = null, fullNameError = null, passwordError = null, confirmPasswordError = null, offerRegistration = false)
            }
            AuthIntent.SwitchToSignUp -> _state.update {
                // Keep the email/password already typed — the user just needs to add a name to register.
                it.copy(isSignUpMode = true, confirmPassword = it.password, error = null, socialError = null, offerRegistration = false)
            }
            AuthIntent.Submit -> submit()
            is AuthIntent.SocialSignIn -> startSocialSignIn(intent.provider)
            is AuthIntent.SocialSignInFinished -> finishSocialSignIn(intent.outcome)
            AuthIntent.AppResumed -> onAppResumed()

            AuthIntent.OpenPasswordReset -> _state.update {
                it.copy(passwordReset = PasswordResetState(email = it.email.trim()))
            }
            AuthIntent.DismissPasswordReset -> _state.update { it.copy(passwordReset = null) }
            is AuthIntent.ResetEmailChanged -> updateReset { it.copy(email = intent.value, error = null) }
            is AuthIntent.ResetCodeChanged -> updateReset { it.copy(code = intent.value.filter(Char::isDigit), error = null) }
            is AuthIntent.ResetNewPasswordChanged -> updateReset { it.copy(newPassword = intent.value, error = null) }
            AuthIntent.SendResetCode -> sendResetCode()
            AuthIntent.ConfirmPasswordReset -> confirmPasswordReset()
        }
    }

    private fun startSocialSignIn(provider: SocialProvider) {
        if (_state.value.isBusy) return
        // Flip the in-flight flag synchronously so a double-tap can't launch a second flow.
        _state.update { it.copy(socialLoading = provider, error = null, socialError = null, offerRegistration = false) }
        viewModelScope.launch { effectsChannel.send(AuthEffect.LaunchSocialSignIn(provider)) }
    }

    private fun onAppResumed() {
        val provider = _state.value.socialLoading ?: return
        viewModelScope.launch {
            // A successful redirect delivers the session right after resume (deep link / callback);
            // give it a moment, then give up on a flow that clearly isn't coming back.
            val authed = withTimeoutOrNull(RESUME_GRACE) { authRepository.isAuthenticated.first { it } } == true
            if (!authed) _state.update { if (it.socialLoading == provider) it.copy(socialLoading = null) else it }
        }
    }

    private fun finishSocialSignIn(outcome: SocialSignInOutcome) {
        when (outcome) {
            SocialSignInOutcome.Success -> viewModelScope.launch {
                // KMPAuth returns once Supabase has the session; give isAuthenticated (a stateIn over
                // sessionStatus) a moment to catch up before leaving the screen.
                val authed = withTimeoutOrNull(10.seconds) { authRepository.isAuthenticated.first { it } } == true
                _state.update { it.copy(socialLoading = null) }
                if (authed) {
                    // Best-effort OS restore-credential registration, same as the email path.
                    viewModelScope.launch { restoreCredentials.registerForCurrentSession() }
                    effectsChannel.send(AuthEffect.Success)
                }
            }
            SocialSignInOutcome.Cancelled -> _state.update { it.copy(socialLoading = null) }
            is SocialSignInOutcome.Failure -> {
                Napier.w(tag = "AuthViewModel") { "Social sign-in failed: ${outcome.message}" }
                _state.update { it.copy(socialLoading = null, socialError = strings.auth.error) }
            }
        }
    }

    private companion object {
        /** Supabase email OTPs are 6 digits by default (configurable up to 10). */
        const val RESET_CODE_MIN_LENGTH = 6

        /** How long after returning to the app a social flow may still deliver its session. */
        val RESUME_GRACE = 3.seconds
    }

    private inline fun updateReset(transform: (PasswordResetState) -> PasswordResetState) =
        _state.update { state -> state.passwordReset?.let { state.copy(passwordReset = transform(it)) } ?: state }

    private fun sendResetCode() {
        val reset = _state.value.passwordReset ?: return
        if (reset.isLoading) return
        val email = reset.email.trim()
        if (!isValidEmail(email)) {
            updateReset { it.copy(error = strings.authExtra.resetInvalidEmail) }
            return
        }
        updateReset { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            authRepository.sendPasswordResetCode(email)
                .onSuccess { updateReset { it.copy(isLoading = false, codeSent = true, email = email) } }
                .onFailure { e ->
                    Napier.w(tag = "AuthViewModel", throwable = e) { "sendPasswordResetCode failed" }
                    updateReset { it.copy(isLoading = false, error = strings.auth.error) }
                }
        }
    }

    private fun confirmPasswordReset() {
        val reset = _state.value.passwordReset ?: return
        if (reset.isLoading || !reset.codeSent) return
        if (reset.code.length < RESET_CODE_MIN_LENGTH) {
            updateReset { it.copy(error = strings.authExtra.resetCodeInvalid) }
            return
        }
        if (!isStrongEnoughPassword(reset.newPassword)) {
            updateReset { it.copy(error = strings.authExtra.passwordTooShort) }
            return
        }
        updateReset { it.copy(isLoading = true, error = null) }
        viewModelScope.launch {
            authRepository.resetPasswordWithCode(reset.email, reset.code, reset.newPassword)
                .onSuccess {
                    _state.update { it.copy(passwordReset = null, email = reset.email, password = "") }
                    viewModelScope.launch { restoreCredentials.registerForCurrentSession() }
                    effectsChannel.send(AuthEffect.Success)
                }
                .onFailure { e ->
                    Napier.w(tag = "AuthViewModel", throwable = e) { "resetPasswordWithCode failed" }
                    updateReset { it.copy(isLoading = false, error = strings.authExtra.resetCodeInvalid) }
                }
        }
    }

    private fun submit() {
        val current = _state.value
        val strings = resolveStrings(appSettings.locale)

        if (current.isSignUpMode) {
            val fullNameError = if (!isValidFullName(current.fullName)) strings.fullNameError else null
            val passwordError = if (!isStrongEnoughPassword(current.password)) strings.authExtra.passwordTooShort else null
            val confirmPasswordError = if (current.password != current.confirmPassword) strings.auth.passwordMismatch else null
            if (fullNameError != null || passwordError != null || confirmPasswordError != null) {
                _state.update { it.copy(fullNameError = fullNameError, passwordError = passwordError, confirmPasswordError = confirmPasswordError) }
                return
            }
        }

        viewModelScope.launch {
            _state.update { it.copy(isLoading = true, error = null, socialError = null) }
            val result = if (current.isSignUpMode) {
                authRepository.signUp(current.email.trim(), current.password)
            } else {
                authRepository.signIn(current.email.trim(), current.password)
            }
            result
                .onSuccess {
                    if (current.isSignUpMode) {
                        // Independent writes against the profile just created by signUp() above — run
                        // concurrently rather than paying for two round trips back to back.
                        coroutineScope {
                            launch {
                                authRepository.updateProfile(current.fullName.trim(), current.phone)
                                    .onFailure { Napier.w(tag = "AuthViewModel", throwable = it) { "submit: updateProfile failed after sign-up" } }
                            }
                            current.avatarPicked?.let { picked ->
                                launch {
                                    authRepository.updateAvatar(picked.bytes, picked.fileExtension)
                                        .onFailure { Napier.w(tag = "AuthViewModel", throwable = it) { "submit: updateAvatar failed after sign-up" } }
                                }
                            }
                        }
                    }
                    // Register an OS restore credential so this account can be restored with zero
                    // taps on the user's next device. Best-effort and no-op unless the feature is
                    // enabled — fire-and-forget so it never delays or fails the sign-in.
                    viewModelScope.launch { restoreCredentials.registerForCurrentSession() }
                    _state.update { it.copy(isLoading = false) }
                    effectsChannel.send(AuthEffect.Success)
                }
                .onFailure {
                    // On a failed sign-in, offer registration: Supabase can't tell us whether the
                    // email is unknown or the password is just wrong, so the prompt covers both.
                    _state.update {
                        it.copy(
                            isLoading = false,
                            error = resolveStrings(appSettings.locale).auth.error,
                            offerRegistration = !current.isSignUpMode,
                        )
                    }
                }
        }
    }
}
