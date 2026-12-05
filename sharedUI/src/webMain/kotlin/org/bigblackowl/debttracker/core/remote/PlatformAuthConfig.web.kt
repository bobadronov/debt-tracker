package org.bigblackowl.debttracker.core.remote

import io.github.jan.supabase.auth.AuthConfig
import kotlinx.browser.window

/**
 * supabase-kt's web default redirect is `window.location.origin`, which drops the GitHub Pages
 * sub-path — redirect back to the current page instead (no query/hash; must be in the Supabase
 * redirect allow-list). Also used by sign-up confirmation and password-reset emails.
 */
internal actual fun AuthConfig.configurePlatformAuth() {
    defaultRedirectUrl = window.location.href.substringBefore('?').substringBefore('#')
}
