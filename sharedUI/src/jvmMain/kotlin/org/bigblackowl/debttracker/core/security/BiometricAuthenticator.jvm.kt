package org.bigblackowl.debttracker.core.security

import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalInspectionMode
import com.ucasoft.koncierge.Koncierge

/**
 * Desktop biometrics via Koncierge: Windows Hello (x64), Touch ID (macOS arm64), fprintd (Linux).
 * Where none is available `isAvailable()` is false and the app falls back to the PIN.
 */
@Composable
actual fun rememberBiometricAuthenticator(): BiometricAuthenticator {
    val inPreview = LocalInspectionMode.current
    return remember(inPreview) {
        if (inPreview) NoopBiometricAuthenticator else KonciergeBiometricAuthenticator(Koncierge())
    }
}
