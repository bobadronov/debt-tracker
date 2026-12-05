package org.bigblackowl.debttracker.core.auth

import androidx.compose.runtime.Composable
import com.mmk.kmpauth.core.KMPAuthConfiguration
import com.mmk.kmpauth.core.SignInState
import com.mmk.kmpauth.core.auth.KMPAuthUser
import com.mmk.kmpauth.core.auth.rememberOAuthState

/** Google goes through the Supabase OAuth browser flow here — no native Google SDK to configure. */
internal actual fun KMPAuthConfiguration.configurePlatformProviders() = Unit

/** Desktop: supabase-kt's loopback callback server (http://localhost:<random port>) finishes the PKCE exchange. */
@Composable
actual fun rememberGoogleSignInState(onResult: (Result<KMPAuthUser>) -> Unit): SignInState =
    rememberOAuthState(provider = "google", onResult = onResult)
