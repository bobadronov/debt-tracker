package org.bigblackowl.debttracker.core.remote

import io.github.jan.supabase.SupabaseClient
import io.github.jan.supabase.auth.Auth
import io.github.jan.supabase.auth.FlowType
import io.github.jan.supabase.auth.SessionManager
import io.github.jan.supabase.createSupabaseClient
import io.github.jan.supabase.postgrest.Postgrest
import io.github.jan.supabase.realtime.Realtime
import io.github.jan.supabase.storage.Storage
import org.bigblackowl.debttracker.BuildConfig

/**
 * supabase-kt client (spec §1.1) — the "debt-tracker" project (nywvasgnbgnixfjzadbu),
 * created and migrated in Phase 6 via the Supabase MCP. The Ktor engine is picked
 * automatically from each platform's classpath (okhttp — Android/Desktop, darwin — iOS).
 *
 * @param sessionManager Platform-specific encrypted session storage (see [org.bigblackowl.debttracker.core.di.platformDataModule]) —
 * `null` (Web) falls back to supabase-kt's own default [io.github.jan.supabase.auth.SettingsSessionManager] (localStorage there).
 */
fun createAppSupabaseClient(sessionManager: SessionManager?): SupabaseClient = createSupabaseClient(
    supabaseUrl = BuildConfig.SUPABASE_URL,
    supabaseKey = BuildConfig.SUPABASE_ANON_KEY,
) {
    install(Auth) {
        // PKCE for the KMPAuth OAuth browser flows (Google on Desktop/Web/iOS, GitHub everywhere) —
        // the desktop loopback server, web page reload and mobile deep link all finish it with
        // exchangeCodeForSession / the platform's automatic URL detection.
        flowType = FlowType.PKCE
        // Deep-link the OAuth callback lands on for the mobile targets: debttracker://login-callback
        // (registered in AndroidManifest.xml and iOS Info.plist). Ignored on JVM/Web.
        scheme = "debttracker"
        host = "login-callback"
        this.sessionManager = sessionManager
        configurePlatformAuth()
    }
    install(Postgrest)
    install(Realtime)
    install(Storage)
}
