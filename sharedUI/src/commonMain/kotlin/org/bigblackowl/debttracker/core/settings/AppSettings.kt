package org.bigblackowl.debttracker.core.settings

import androidx.compose.runtime.mutableStateOf
import com.russhwolf.settings.Settings
import org.bigblackowl.debttracker.core.security.PinHasher
import org.bigblackowl.debttracker.core.security.hexToByteArray
import org.bigblackowl.debttracker.core.security.toHex
import kotlin.reflect.KProperty
import kotlin.uuid.ExperimentalUuidApi
import kotlin.uuid.Uuid

/**
 * User settings (spec §9.1 `profiles`, local counterpart). Fields that affect the UI
 * (protectionEnabled/biometricEnabled/theme) are made Compose-reactive via
 * [mutableStateOf], so SettingsScreen can change them and the rest of the app (AppTheme,
 * AuthGate) sees the change immediately — without a separate DataStore/Flow layer.
 */
class AppSettings(private val settings: Settings) {

    var protectionEnabled: Boolean by SettingsBooleanState(settings, KEY_PROTECTION_ENABLED, false)
    var biometricEnabled: Boolean by SettingsBooleanState(settings, KEY_BIOMETRIC_ENABLED, false)
    /** Whether the first-launch "enable protection" onboarding screen has already been shown. */
    var hasSeenProtectionOnboarding: Boolean by SettingsBooleanState(settings, KEY_PROTECTION_ONBOARDING_SEEN, false)
    /** Whether the first-launch "sign in for Account+Sync" onboarding screen has already been shown. */
    var hasSeenAccountOnboarding: Boolean by SettingsBooleanState(settings, KEY_ACCOUNT_ONBOARDING_SEEN, false)
    var hapticEnabled: Boolean by SettingsBooleanState(settings, KEY_HAPTIC_ENABLED, true)
    /** User's own on/off switch for system notifications from [org.bigblackowl.debttracker.core.notifications.NotificationsPoller] (Settings → Preferences) — independent of, and gated behind, the OS-level permission. On by default. */
    var notificationsEnabled: Boolean by SettingsBooleanState(settings, KEY_NOTIFICATIONS_ENABLED, true)
    /** Redacts amounts/names in the OS notification body ([org.bigblackowl.debttracker.core.notifications.formatBody]) — the in-app notification history always shows full detail regardless. Off by default. */
    var hideAmountsInNotifications: Boolean by SettingsBooleanState(settings, KEY_HIDE_AMOUNTS_IN_NOTIFICATIONS, false)
    var theme: String by SettingsStringState(settings, KEY_THEME, "system")
    /** "system" | "uk" | "en" — resolved to a [org.bigblackowl.debttracker.core.i18n.Strings] set via [org.bigblackowl.debttracker.core.i18n.resolveStrings]. */
    var locale: String by SettingsStringState(settings, KEY_LOCALE, "system")
    /** Desktop-only: closing the window hides it to the system tray instead of quitting (desktopApp's `main.kt`). Off by default so closing the window keeps its usual meaning. */
    var runInBackground: Boolean by SettingsBooleanState(settings, KEY_RUN_IN_BACKGROUND, false)

    /** Locally-saved "my contact card" for the QR share screen (org.bigblackowl.debttracker.ui.screens.qr) —
     * default source when signed out, persisted edit-override when signed in. */
    var myCardName: String by SettingsStringState(settings, KEY_MY_CARD_NAME, "")
    var myCardPhone: String by SettingsStringState(settings, KEY_MY_CARD_PHONE, "")
    var myCardEmail: String by SettingsStringState(settings, KEY_MY_CARD_EMAIL, "")

    /** Newline-joined [org.bigblackowl.debttracker.domain.model.ContactSuggestion.key]s removed from the contact picker (device-local). */
    var hiddenContactKeys: String by SettingsStringState(settings, KEY_HIDDEN_CONTACT_KEYS, "")

    /** Whether a desktop app-lock PIN has been set up. */
    val hasPinCode: Boolean
        get() = settings.getStringOrNull(KEY_PIN_HASH) != null

    /** Stable per-install id for this device's row in `user_sessions` (Settings → Active devices) — generated once, then persisted. */
    @OptIn(ExperimentalUuidApi::class)
    val deviceSessionId: String by lazy {
        settings.getStringOrNull(KEY_DEVICE_SESSION_ID) ?: Uuid.random().toString().also {
            settings.putString(KEY_DEVICE_SESSION_ID, it)
        }
    }

    /**
     * ISO-8601 (`kotlin.time.Instant.toString()`) cursor for [org.bigblackowl.debttracker.core.notifications.NotificationsPoller] —
     * the `created_at` of the last system notification already shown on this device. `null` —
     * none shown yet. Not Compose-reactive (not UI state), so a plain get/set over Settings.
     */
    var lastSeenNotificationAt: String?
        get() = settings.getStringOrNull(KEY_LAST_SEEN_NOTIFICATION_AT)
        set(value) {
            if (value == null) settings.remove(KEY_LAST_SEEN_NOTIFICATION_AT)
            else settings.putString(KEY_LAST_SEEN_NOTIFICATION_AT, value)
        }

    /** Whether the app has already asked the OS for notification permission (Android 13+/iOS/Web) — asked once, not on every launch. */
    var notificationsPermissionRequested: Boolean by SettingsBooleanState(settings, KEY_NOTIFICATIONS_PERMISSION_REQUESTED, false)

    /**
     * Supabase `user_id` of whoever's data currently occupies the local Room cache — `null` means
     * the cache has never been synced to any account (pure local-only, or freshly cleared).
     * [org.bigblackowl.debttracker.data.sync.SyncCoordinator] uses this to tell "first sign-in from
     * local-only" (migrate the existing local rows into the new account, as onboarding promises)
     * apart from "signing in to a DIFFERENT account on a device that still has a prior account's
     * cached data because it was never explicitly signed out of" (wipe the stale rows first, so
     * they don't render mixed into the new account's list or get pushed under the wrong user_id).
     * Not UI state.
     */
    var lastSyncedUserId: String?
        get() = settings.getStringOrNull(KEY_LAST_SYNCED_USER_ID)
        set(value) {
            if (value == null) settings.remove(KEY_LAST_SYNCED_USER_ID)
            else settings.putString(KEY_LAST_SYNCED_USER_ID, value)
        }

    /**
     * The last successful exchange rate snapshot, serialized by [org.bigblackowl.debttracker.data.remote.HttpExchangeRatesRepository]
     * (a single JSON map `source -> snapshot`). `null` — never loaded yet. Not UI state.
     */
    var exchangeRatesCache: String?
        get() = settings.getStringOrNull(KEY_EXCHANGE_RATES_CACHE)
        set(value) {
            if (value == null) settings.remove(KEY_EXCHANGE_RATES_CACHE)
            else settings.putString(KEY_EXCHANGE_RATES_CACHE, value)
        }

    /** Last chosen rate source ([org.bigblackowl.debttracker.domain.model.RateSource] name); `null` — default. Not UI state. */
    var exchangeRatesSource: String?
        get() = settings.getStringOrNull(KEY_EXCHANGE_RATES_SOURCE)
        set(value) {
            if (value == null) settings.remove(KEY_EXCHANGE_RATES_SOURCE)
            else settings.putString(KEY_EXCHANGE_RATES_SOURCE, value)
        }

    /** Last chosen base currency (ISO code) for sources with an arbitrary base; `null` — default. Not UI state. */
    var exchangeRatesBase: String?
        get() = settings.getStringOrNull(KEY_EXCHANGE_RATES_BASE)
        set(value) {
            if (value == null) settings.remove(KEY_EXCHANGE_RATES_BASE)
            else settings.putString(KEY_EXCHANGE_RATES_BASE, value)
        }

    /** Currencies pinned by the user on the rates screen — CSV of ISO codes. Empty string — none. Not UI state. */
    var exchangeRatesPinnedCsv: String
        get() = settings.getString(KEY_EXCHANGE_RATES_PINNED, "")
        set(value) = settings.putString(KEY_EXCHANGE_RATES_PINNED, value)

    /**
     * Whether an OS restore credential (zero-tap sign-in) has already been registered for the
     * account signed in on this install — a local guard so [org.bigblackowl.debttracker.data.remote.RestoreCredentialCoordinator]
     * doesn't re-run the register round trip on every sign-in. Cleared on sign-out. Not UI state.
     */
    var restoreCredentialRegistered: Boolean
        get() = settings.getBoolean(KEY_RESTORE_CREDENTIAL_REGISTERED, false)
        set(value) = settings.putBoolean(KEY_RESTORE_CREDENTIAL_REGISTERED, value)

    /** Salts+hashes [pin] before persisting it (see [PinHasher]) — the raw PIN is never stored. */
    fun setPinCode(pin: String) {
        val salt = PinHasher.newSalt()
        settings.putString(KEY_PIN_SALT, salt.toHex())
        settings.putString(KEY_PIN_HASH, PinHasher.hash(pin, salt).toHex())
        resetPinFailures()
    }

    fun verifyPinCode(pin: String): Boolean {
        val saltHex = settings.getStringOrNull(KEY_PIN_SALT) ?: return false
        val hashHex = settings.getStringOrNull(KEY_PIN_HASH) ?: return false
        return PinHasher.matches(pin, saltHex.hexToByteArray(), hashHex.hexToByteArray())
    }

    /**
     * Wipes the app-lock PIN itself, not just the [protectionEnabled]/[biometricEnabled] flags —
     * called on sign-out ([org.bigblackowl.debttracker.domain.usecase.ClearLocalCacheUseCase]) so
     * the PIN this account's user chose can't outlive the account on this device: without this,
     * [hasPinCode] would still be true after sign-out, and the *next* person to sign in here would
     * either inherit the previous user's PIN gate or (if they also disable/re-enable protection)
     * have their new PIN silently coexist with the stale hash. Local-only — never touches Supabase.
     */
    fun clearPinCode() {
        settings.remove(KEY_PIN_SALT)
        settings.remove(KEY_PIN_HASH)
        resetPinFailures()
    }

    /**
     * Raw stored PIN hash (hex) — read/written by Koncierge's `PinCodeStoreProvider` on Android/Desktop
     * (see `KonciergeAppLockPinStore`), so the hash format stays the one [setPinCode]/[verifyPinCode]
     * use and PINs set before the Koncierge migration keep working.
     */
    internal var pinHashHex: String?
        get() = settings.getStringOrNull(KEY_PIN_HASH)
        set(value) {
            if (value == null) settings.remove(KEY_PIN_HASH) else settings.putString(KEY_PIN_HASH, value)
        }

    /** The current PIN salt, created on first use. */
    internal fun pinSalt(): ByteArray =
        settings.getStringOrNull(KEY_PIN_SALT)?.hexToByteArray()
            ?: PinHasher.newSalt().also { settings.putString(KEY_PIN_SALT, it.toHex()) }

    /** Replaces the PIN salt — called right before a new PIN is hashed and stored. */
    internal fun rotatePinSalt() {
        settings.putString(KEY_PIN_SALT, PinHasher.newSalt().toHex())
    }

    /**
     * Wrong PINs entered in a row on the AuthGate (see [org.bigblackowl.debttracker.domain.security.PinLockoutPolicy]).
     * Persisted so killing the app doesn't reset the counter. Not UI state.
     */
    var pinFailedAttempts: Int
        get() = settings.getInt(KEY_PIN_FAILED_ATTEMPTS, 0)
        set(value) = settings.putInt(KEY_PIN_FAILED_ATTEMPTS, value)

    /** Epoch millis until which PIN entry is locked out; 0 — not locked. Not UI state. */
    var pinLockedUntilEpochMs: Long
        get() = settings.getLong(KEY_PIN_LOCKED_UNTIL, 0L)
        set(value) = settings.putLong(KEY_PIN_LOCKED_UNTIL, value)

    fun resetPinFailures() {
        settings.remove(KEY_PIN_FAILED_ATTEMPTS)
        settings.remove(KEY_PIN_LOCKED_UNTIL)
    }

    init {
        // One-time migration off the pre-hashing plaintext `pin_code` key.
        settings.getStringOrNull(KEY_PIN_CODE_LEGACY)?.let { legacyPin ->
            setPinCode(legacyPin)
            settings.remove(KEY_PIN_CODE_LEGACY)
        }
    }

    private companion object {
        const val KEY_PROTECTION_ENABLED = "protection_enabled"
        const val KEY_BIOMETRIC_ENABLED = "biometric_enabled"
        const val KEY_PROTECTION_ONBOARDING_SEEN = "protection_onboarding_seen"
        const val KEY_ACCOUNT_ONBOARDING_SEEN = "account_onboarding_seen"
        const val KEY_PIN_CODE_LEGACY = "pin_code"
        const val KEY_PIN_SALT = "pin_salt"
        const val KEY_PIN_HASH = "pin_hash"
        const val KEY_PIN_FAILED_ATTEMPTS = "pin_failed_attempts"
        const val KEY_PIN_LOCKED_UNTIL = "pin_locked_until"
        const val KEY_HAPTIC_ENABLED = "haptic_enabled"
        const val KEY_NOTIFICATIONS_ENABLED = "notifications_enabled"
        const val KEY_HIDE_AMOUNTS_IN_NOTIFICATIONS = "hide_amounts_in_notifications"
        const val KEY_THEME = "theme"
        const val KEY_LOCALE = "locale"
        const val KEY_DEVICE_SESSION_ID = "device_session_id"
        const val KEY_RUN_IN_BACKGROUND = "run_in_background"
        const val KEY_MY_CARD_NAME = "my_card_name"
        const val KEY_MY_CARD_PHONE = "my_card_phone"
        const val KEY_MY_CARD_EMAIL = "my_card_email"
        const val KEY_HIDDEN_CONTACT_KEYS = "hidden_contact_keys"
        const val KEY_LAST_SEEN_NOTIFICATION_AT = "last_seen_notification_at"
        const val KEY_NOTIFICATIONS_PERMISSION_REQUESTED = "notifications_permission_requested"
        const val KEY_LAST_SYNCED_USER_ID = "last_synced_user_id"
        const val KEY_RESTORE_CREDENTIAL_REGISTERED = "restore_credential_registered"
        const val KEY_EXCHANGE_RATES_CACHE = "exchange_rates_cache"
        const val KEY_EXCHANGE_RATES_SOURCE = "exchange_rates_source"
        const val KEY_EXCHANGE_RATES_BASE = "exchange_rates_base"
        const val KEY_EXCHANGE_RATES_PINNED = "exchange_rates_pinned"
    }
}

private class SettingsBooleanState(
    private val settings: Settings,
    private val key: String,
    default: Boolean,
) {
    private val state = mutableStateOf(settings.getBoolean(key, default))
    operator fun getValue(thisRef: Any?, property: KProperty<*>): Boolean = state.value
    operator fun setValue(thisRef: Any?, property: KProperty<*>, value: Boolean) {
        state.value = value
        settings.putBoolean(key, value)
    }
}

private class SettingsStringState(
    private val settings: Settings,
    private val key: String,
    default: String,
) {
    private val state = mutableStateOf(settings.getString(key, default))
    operator fun getValue(thisRef: Any?, property: KProperty<*>): String = state.value
    operator fun setValue(thisRef: Any?, property: KProperty<*>, value: String) {
        state.value = value
        settings.putString(key, value)
    }
}
