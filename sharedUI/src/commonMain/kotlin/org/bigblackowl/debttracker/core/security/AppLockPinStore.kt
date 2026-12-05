package org.bigblackowl.debttracker.core.security

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bigblackowl.debttracker.core.settings.AppSettings

/**
 * App-lock PIN storage + verification. Bound per platform in `platformDataModule()`: Android/Desktop
 * go through Koncierge's `Authenticator` (`KonciergeAppLockPinStore`), iOS/Web use
 * [SettingsAppLockPinStore]. Both read/write the same salted [PinHasher] hash in [AppSettings], so a
 * PIN stays valid whichever implementation set it.
 */
interface AppLockPinStore {
    val isPinSet: Boolean
    suspend fun store(pin: String)
    suspend fun verify(pin: String): Boolean
    fun clear()
}

/** [AppLockPinStore] straight over [AppSettings] — iOS/Web, and tests. */
class SettingsAppLockPinStore(private val settings: AppSettings) : AppLockPinStore {
    override val isPinSet: Boolean get() = settings.hasPinCode

    // PinHasher runs 100k SHA-256 rounds — keep it off the main thread.
    override suspend fun store(pin: String) = withContext(Dispatchers.Default) { settings.setPinCode(pin) }

    override suspend fun verify(pin: String): Boolean = withContext(Dispatchers.Default) { settings.verifyPinCode(pin) }

    override fun clear() = settings.clearPinCode()
}
