package org.bigblackowl.debttracker.core.security

import com.ucasoft.koncierge.BiometricResults
import com.ucasoft.koncierge.Koncierge
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext

/**
 * [BiometricAuthenticator] over Koncierge — Android `BiometricPrompt` (biometric or device
 * credential), and on Desktop Windows Hello / macOS Touch ID / Linux fprintd.
 *
 * Koncierge takes a single message, so [authenticate] passes the more specific `subtitle` when given.
 */
internal class KonciergeBiometricAuthenticator(private val koncierge: Koncierge) : BiometricAuthenticator {

    // Desktop loads a native library (JNA) / probes fprintd on first call — keep it off the main thread.
    override suspend fun isAvailable(): Boolean =
        withContext(Dispatchers.IO) { runCatching { koncierge.isBiometricAvailable() }.getOrDefault(false) }

    override suspend fun authenticate(title: String, subtitle: String?): BiometricResult = try {
        koncierge.authenticate(subtitle ?: title).toBiometricResult()
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        BiometricResult.ERROR
    }
}

internal fun BiometricResults.toBiometricResult(): BiometricResult = when (this) {
    BiometricResults.AuthenticationSuccessful -> BiometricResult.SUCCESS
    BiometricResults.AuthenticationCancelled -> BiometricResult.CANCELLED
    BiometricResults.AuthenticationFailed -> BiometricResult.FAILED
    BiometricResults.HardwareUnavailable,
    BiometricResults.FeatureUnavailable,
    BiometricResults.NotEnrolled -> BiometricResult.NOT_AVAILABLE
    BiometricResults.Locked,
    BiometricResults.Available,
    is BiometricResults.AuthenticationError -> BiometricResult.ERROR
}

/** Used where there is no host for a prompt (layout preview renderer, no FragmentActivity). */
internal object NoopBiometricAuthenticator : BiometricAuthenticator {
    override suspend fun isAvailable(): Boolean = false
    override suspend fun authenticate(title: String, subtitle: String?): BiometricResult = BiometricResult.NOT_AVAILABLE
}
