package org.bigblackowl.debttracker.core.auth

import androidx.compose.runtime.Composable
import com.mmk.kmpauth.core.KMPAuth
import com.mmk.kmpauth.core.KMPAuthConfiguration
import com.mmk.kmpauth.core.SignInState
import com.mmk.kmpauth.core.auth.KMPAuthUser
import com.mmk.kmpauth.core.auth.KMPAuthUserCancelledException
import com.mmk.kmpauth.core.auth.rememberGithubAuthState
import com.mmk.kmpauth.supabase.supabase
import io.github.jan.supabase.SupabaseClient

/** Third-party sign-in options on the auth screen, all run by KMPAuth over the Supabase backend. */
enum class SocialProvider { GOOGLE, GITHUB }

sealed interface SocialSignInOutcome {
    /** A Supabase session is now active (on Web: the page is navigating away to the provider). */
    data object Success : SocialSignInOutcome

    /** The user dismissed the account picker / consent screen. Not an error — show nothing. */
    data object Cancelled : SocialSignInOutcome

    /** Anything else (no Play Services, network failure, token rejected, misconfiguration). */
    data class Failure(val message: String?) : SocialSignInOutcome
}

fun Result<KMPAuthUser>.toSocialOutcome(): SocialSignInOutcome = fold(
    onSuccess = { SocialSignInOutcome.Success },
    onFailure = {
        if (it is KMPAuthUserCancelledException) SocialSignInOutcome.Cancelled
        else SocialSignInOutcome.Failure(it.message)
    },
)

/**
 * Registers the app's own [SupabaseClient] (session storage, PKCE, deep-link scheme already set up
 * in `createAppSupabaseClient`) as KMPAuth's backend, plus per-platform providers
 * ([configurePlatformProviders] — Google's server client id on Android). Called once from `initKoin`.
 */
fun initKmpAuth(client: SupabaseClient) {
    KMPAuth.initialize {
        supabase(client)
        configurePlatformProviders()
    }
}

internal expect fun KMPAuthConfiguration.configurePlatformProviders()

/**
 * "Continue with Google". Android — KMPAuth's native Credential Manager flow (ID token exchanged
 * for a Supabase session); Desktop/Web/iOS — KMPAuth's Supabase OAuth browser flow (desktop loopback
 * server / web page redirect / iOS `debttracker://login-callback` deep link), which needs no Google SDK.
 */
@Composable
expect fun rememberGoogleSignInState(onResult: (Result<KMPAuthUser>) -> Unit): SignInState

/** "Continue with GitHub" — Supabase OAuth browser flow on every platform. */
@Composable
fun rememberGithubSignInState(onResult: (Result<KMPAuthUser>) -> Unit): SignInState =
    rememberGithubAuthState(onResult = onResult)
