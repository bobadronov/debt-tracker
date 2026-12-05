package org.bigblackowl.debttracker.core.security

import com.ucasoft.koncierge.Authenticator
import com.ucasoft.koncierge.Koncierge
import com.ucasoft.koncierge.hash.PinCodeHashProvider
import com.ucasoft.koncierge.store.PinCodeStoreProvider
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import org.bigblackowl.debttracker.core.settings.AppSettings

/**
 * [AppLockPinStore] backed by Koncierge's [Authenticator]. Its default providers (unsalted SHA-256 in
 * a separate Settings file) are swapped for ones over [AppSettings]'s salted, stretched [PinHasher]
 * hash — so the PIN keeps its brute-force cost and PINs set before the migration still verify.
 *
 * [koncierge] is only needed by [Authenticator]'s biometric half, which isn't used here (biometry goes
 * through [KonciergeBiometricAuthenticator], which needs a live Activity on Android).
 */
internal class KonciergeAppLockPinStore(
    private val settings: AppSettings,
    koncierge: Koncierge,
) : AppLockPinStore {

    private val authenticator = Authenticator(
        koncierge = koncierge,
        pinCodeHashProvider = AppSettingsPinHashProvider(settings),
        pinCodeStoreProvider = AppSettingsPinStoreProvider(settings),
    )

    override val isPinSet: Boolean get() = authenticator.isPinCodeSet

    override suspend fun store(pin: String) {
        settings.rotatePinSalt()
        authenticator.storePinCode(pin)
        settings.resetPinFailures()
    }

    override suspend fun verify(pin: String): Boolean = authenticator.verifyPinCode(pin)

    override fun clear() = settings.clearPinCode()
}

private class AppSettingsPinHashProvider(private val settings: AppSettings) : PinCodeHashProvider {
    // 100k SHA-256 rounds — off the main thread.
    override suspend fun hash(pinCode: String): String =
        withContext(Dispatchers.Default) { PinHasher.hash(pinCode, settings.pinSalt()).toHex() }
}

private class AppSettingsPinStoreProvider(private val settings: AppSettings) : PinCodeStoreProvider {
    override val pinCodeKey: String = "pin_hash"
    override fun store(pinCode: String) {
        settings.pinHashHex = pinCode
    }
    override fun remove() = settings.clearPinCode()
    override fun get(): String? = settings.pinHashHex
}
