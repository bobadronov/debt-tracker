package org.bigblackowl.debttracker.ui.screens.auth

import org.bigblackowl.debttracker.core.auth.SocialProvider
import org.bigblackowl.debttracker.core.auth.SocialSignInOutcome
import org.bigblackowl.debttracker.core.media.PickedImage

/** MVI contract for [AuthScreen] — email/password sign in, or sign up (+ name/phone/avatar) against Supabase Auth, plus Google/GitHub via KMPAuth. */
data class AuthState(
    val email: String = "",
    val password: String = "",
    val confirmPassword: String = "",
    val fullName: String = "",
    val phone: String = "",
    val avatarPicked: PickedImage? = null,
    val isSignUpMode: Boolean = false,
    val isLoading: Boolean = false,
    /** A Google/GitHub flow is running — its button shows a spinner and the form is disabled. */
    val socialLoading: SocialProvider? = null,
    val error: String? = null,
    /** Google/GitHub failure — shown under the provider buttons, never on the password field. */
    val socialError: String? = null,
    val fullNameError: String? = null,
    val passwordError: String? = null,
    val confirmPasswordError: String? = null,
    /**
     * Set after a failed sign-in so the screen can offer to switch to registration. Supabase Auth
     * deliberately returns the same `invalid_credentials` error for an unknown email and a wrong
     * password (anti-enumeration), so this can't be limited to a true "user not found" — the prompt
     * is worded to cover both.
     */
    val offerRegistration: Boolean = false,
    /** "Forgot password?" dialog; null — closed. */
    val passwordReset: PasswordResetState? = null,
) {
    val isBusy: Boolean get() = isLoading || socialLoading != null
}

/** Two-step, code-based password reset: send a code to [email], then enter it with a new password. */
data class PasswordResetState(
    val email: String = "",
    val code: String = "",
    val newPassword: String = "",
    val codeSent: Boolean = false,
    val isLoading: Boolean = false,
    val error: String? = null,
)

sealed interface AuthIntent {
    data class EmailChanged(val value: String) : AuthIntent
    data class PasswordChanged(val value: String) : AuthIntent
    data class ConfirmPasswordChanged(val value: String) : AuthIntent
    data class FullNameChanged(val value: String) : AuthIntent
    data class PhoneChanged(val value: String) : AuthIntent
    data class AvatarPicked(val picked: PickedImage) : AuthIntent
    data object ToggleMode : AuthIntent
    /** Jump from a failed sign-in straight into registration, carrying the email/password already typed. */
    data object SwitchToSignUp : AuthIntent
    data object Submit : AuthIntent

    /** "Continue with Google/GitHub" tapped. */
    data class SocialSignIn(val provider: SocialProvider) : AuthIntent
    /** The KMPAuth flow launched by [AuthEffect.LaunchSocialSignIn] finished. */
    data class SocialSignInFinished(val provider: SocialProvider, val outcome: SocialSignInOutcome) : AuthIntent
    /**
     * The app came back to the foreground. A browser OAuth flow (GitHub, Google off-Android) that
     * the user abandoned or that failed server-side never calls back — without this the spinner
     * would hang and lock the whole form.
     */
    data object AppResumed : AuthIntent

    data object OpenPasswordReset : AuthIntent
    data object DismissPasswordReset : AuthIntent
    data class ResetEmailChanged(val value: String) : AuthIntent
    data class ResetCodeChanged(val value: String) : AuthIntent
    data class ResetNewPasswordChanged(val value: String) : AuthIntent
    data object SendResetCode : AuthIntent
    data object ConfirmPasswordReset : AuthIntent
}

sealed interface AuthEffect {
    data object Success : AuthEffect
    /** Start the KMPAuth sign-in state for [provider] — those are composables, so the Screen owns them. */
    data class LaunchSocialSignIn(val provider: SocialProvider) : AuthEffect
}
