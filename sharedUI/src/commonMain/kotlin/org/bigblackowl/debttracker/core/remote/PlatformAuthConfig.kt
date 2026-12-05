package org.bigblackowl.debttracker.core.remote

import io.github.jan.supabase.auth.AuthConfig

/**
 * Per-platform tweaks to supabase-kt's `Auth` plugin for the OAuth (KMPAuth Google/GitHub) flows:
 * Desktop — the loopback callback server; Web — the redirect target. Android/iOS use the
 * `debttracker://login-callback` deep link set in [createAppSupabaseClient].
 */
internal expect fun AuthConfig.configurePlatformAuth()
