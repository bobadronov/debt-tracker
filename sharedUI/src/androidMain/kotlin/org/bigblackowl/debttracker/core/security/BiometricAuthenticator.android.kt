package org.bigblackowl.debttracker.core.security

import android.annotation.SuppressLint
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.platform.LocalContext
import androidx.fragment.app.FragmentActivity
import com.ucasoft.koncierge.Koncierge

/**
 * Koncierge's `BiometricPrompt` wrapper (BIOMETRIC_STRONG, plus DEVICE_CREDENTIAL on API 30+). It needs
 * a [FragmentActivity] host; without one (layout preview) — [NoopBiometricAuthenticator].
 */
@SuppressLint("ContextCastToActivity")
@Composable
actual fun rememberBiometricAuthenticator(): BiometricAuthenticator {
    val activity = LocalContext.current as? FragmentActivity
    return remember(activity) {
        activity?.let { KonciergeBiometricAuthenticator(Koncierge(it)) } ?: NoopBiometricAuthenticator
    }
}
