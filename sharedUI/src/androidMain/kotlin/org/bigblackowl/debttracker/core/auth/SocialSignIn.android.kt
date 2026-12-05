package org.bigblackowl.debttracker.core.auth

import androidx.compose.runtime.Composable
import com.mmk.kmpauth.core.KMPAuthConfiguration
import com.mmk.kmpauth.core.SignInState
import com.mmk.kmpauth.core.auth.KMPAuthUser
import com.mmk.kmpauth.core.auth.rememberOAuthState
import com.mmk.kmpauth.google.google
import com.mmk.kmpauth.google.rememberGoogleAuthState
import org.bigblackowl.debttracker.BuildConfig

/** Web OAuth client id as Credential Manager's `serverClientId` — Supabase checks the ID token's audience against it. */
internal actual fun KMPAuthConfiguration.configurePlatformProviders() {
    val serverClientId = BuildConfig.GOOGLE_SERVER_CLIENT_ID
    if (serverClientId.isNotBlank()) google(serverId = serverClientId)
}

@Composable
actual fun rememberGoogleSignInState(onResult: (Result<KMPAuthUser>) -> Unit): SignInState =
    // Without a server client id the native flow can't be configured — use the browser flow instead.
    if (BuildConfig.GOOGLE_SERVER_CLIENT_ID.isBlank()) rememberOAuthState(provider = "google", onResult = onResult)
    else rememberGoogleAuthState(
        // Also surface accounts never used with this app (first-time sign-in), and always let the
        // user pick rather than silently signing in to the only account.
        filterByAuthorizedAccounts = false,
        isAutoSelectEnabled = false,
        onResult = onResult,
    )
