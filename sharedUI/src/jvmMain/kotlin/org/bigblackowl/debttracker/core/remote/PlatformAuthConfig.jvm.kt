package org.bigblackowl.debttracker.core.remote

import io.github.jan.supabase.auth.AuthConfig
import kotlin.time.Duration.Companion.minutes

/**
 * supabase-kt opens the system browser and finishes the PKCE exchange on a one-shot
 * `http://localhost:<random port>` server (redirect allow-listed as `http://localhost:*` in Supabase).
 * The default 1-minute timeout is too short for a first-time consent screen.
 */
internal actual fun AuthConfig.configurePlatformAuth() {
    httpCallbackConfig {
        timeout = 5.minutes
        htmlTitle = "Debt Tracker"
        redirectHtml = REDIRECT_HTML
    }
}

private const val REDIRECT_HTML =
    "<!doctype html><meta charset=utf-8><title>Debt Tracker</title>" +
        "<body style=\"font-family:system-ui;text-align:center;padding-top:3rem\">" +
        "<h2>You're signed in</h2><p>You can close this window and return to Debt Tracker.</p>"
