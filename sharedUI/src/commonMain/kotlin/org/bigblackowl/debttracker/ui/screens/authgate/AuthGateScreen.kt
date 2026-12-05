package org.bigblackowl.debttracker.ui.screens.authgate

import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.size
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Fingerprint
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.tooling.preview.Devices.DESKTOP
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import org.bigblackowl.debttracker.core.i18n.LocalStrings
import org.bigblackowl.debttracker.core.platform.AppPlatform
import org.bigblackowl.debttracker.core.platform.currentPlatform
import org.bigblackowl.debttracker.core.security.rememberBiometricAuthenticator
import org.bigblackowl.debttracker.core.settings.AppSettings
import org.bigblackowl.debttracker.preview.DebtTrackerPreview
import org.bigblackowl.debttracker.theme.Dimens
import org.bigblackowl.debttracker.ui.components.button.Button
import org.bigblackowl.debttracker.ui.components.button.TextButton
import org.bigblackowl.debttracker.ui.components.unlock.PinUnlockPad
import org.bigblackowl.debttracker.ui.components.unlock.UnlockScaffold
import org.koin.compose.koinInject
import org.koin.compose.viewmodel.koinViewModel
import kotlin.time.Duration.Companion.seconds

/**
 * Auth Gate (spec §6, item 2). The unlock mechanism depends on what's configured (SettingsScreen /
 * ProtectionOnboardingScreen): biometrics (Koncierge on Android/Desktop, LocalAuthentication on iOS)
 * over the PIN pad ([PinUnlockPad] — Koncierge's keypad on Android/Desktop), or the PIN pad alone.
 * Web — this screen isn't rendered there (sign-in is already protected by a mandatory sign-in). All
 * validation, failure handling and PIN lockout live in [AuthGateViewModel]; this screen only renders state.
 */
@Composable
fun AuthGateScreen(onUnlocked: () -> Unit, viewModel: AuthGateViewModel = koinViewModel()) {
    val biometricAuthenticator = rememberBiometricAuthenticator()
    val settings = koinInject<AppSettings>()
    val state by viewModel.state.collectAsStateWithLifecycle()

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                AuthGateEffect.Unlocked -> onUnlocked()
            }
        }
    }

    LaunchedEffect(Unit) {
        if (currentPlatform == AppPlatform.WEB) onUnlocked()
        else viewModel.onIntent(AuthGateIntent.Started(biometricAuthenticator))
    }

    if (currentPlatform == AppPlatform.WEB) return

    AuthGateContent(
        state = state,
        hasPinCode = settings.hasPinCode,
        biometricEnabled = settings.biometricEnabled,
        onRetryBiometric = { viewModel.onIntent(AuthGateIntent.RetryBiometric(biometricAuthenticator)) },
        onSwitchToPin = { viewModel.onIntent(AuthGateIntent.SwitchToPin) },
        onPinEntered = { viewModel.onIntent(AuthGateIntent.PinEntered(it)) },
    )
}

@Composable
private fun AuthGateContent(
    state: AuthGateState,
    hasPinCode: Boolean,
    biometricEnabled: Boolean,
    onRetryBiometric: () -> Unit,
    onSwitchToPin: () -> Unit,
    onPinEntered: (String) -> Unit,
) {
    val strings = LocalStrings.current

    when (state.mode) {
        UnlockMode.BIOMETRIC -> UnlockScaffold(
            title = strings.authGate.title,
            subtitle = if (state.biometricDismissed) strings.authGate.biometricFailed else strings.authGate.biometricPrompt,
        ) {
            if (state.biometricRunning) {
                CircularWavyProgressIndicator(modifier = Modifier.size(Dimens.IconSize.lg))
            } else {
                Icon(
                    Icons.Filled.Fingerprint,
                    contentDescription = null,
                    modifier = Modifier.size(Dimens.IconSize.lg),
                    tint = MaterialTheme.colorScheme.primary,
                )
                Spacer(Modifier.height(Dimens.Spacing.xl))
                Button(onClick = onRetryBiometric, modifier = Modifier.testTag("authGate_retryBiometricButton")) {
                    Text(strings.authGate.retry)
                }
                if (hasPinCode) {
                    TextButton(onClick = onSwitchToPin, modifier = Modifier.testTag("authGate_switchToPinButton")) {
                        Text(strings.authGate.usePinCode)
                    }
                }
            }
        }

        UnlockMode.PIN -> PinUnlockPad(
            title = strings.authGate.title,
            subtitle = strings.authGate.enterPin,
            message = state.error,
            enabled = state.lockoutRemaining == null && !state.verifying,
            showBiometric = biometricEnabled,
            onPinEntered = onPinEntered,
            onBiometric = onRetryBiometric,
        )
    }
}

@Composable
private fun Preview(state: AuthGateState, hasPinCode: Boolean = true, biometricEnabled: Boolean = true) = AuthGateContent(
    state = state,
    hasPinCode = hasPinCode,
    biometricEnabled = biometricEnabled,
    onRetryBiometric = {},
    onSwitchToPin = {},
    onPinEntered = {},
)

@Preview
@Composable
private fun AuthGateScreenLightPhonePreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthGateState(mode = UnlockMode.BIOMETRIC), hasPinCode = false)
}

@Preview
@Composable
private fun AuthGateScreenDarkPhonePreview() = DebtTrackerPreview(darkTheme = true) {
    Preview(AuthGateState(mode = UnlockMode.PIN))
}

@Preview(device = DESKTOP)
@Composable
private fun AuthGateScreenLightDesktopPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthGateState(mode = UnlockMode.PIN), biometricEnabled = false)
}

@Preview(device = DESKTOP)
@Composable
private fun AuthGateScreenDarkDesktopPreview() = DebtTrackerPreview(darkTheme = true) {
    Preview(AuthGateState(mode = UnlockMode.BIOMETRIC), hasPinCode = false)
}

@Preview
@Composable
private fun AuthGateScreenBiometricRunningPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthGateState(mode = UnlockMode.BIOMETRIC, biometricRunning = true), hasPinCode = false)
}

@Preview
@Composable
private fun AuthGateScreenBiometricFailedPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthGateState(mode = UnlockMode.BIOMETRIC, biometricDismissed = true))
}

@Preview
@Composable
private fun AuthGateScreenPinErrorPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthGateState(mode = UnlockMode.PIN, error = "Невірний PIN. Залишилось спроб: 3"))
}

@Preview
@Composable
private fun AuthGateScreenLockedOutPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthGateState(mode = UnlockMode.PIN, lockoutRemaining = 30.seconds, error = "Забагато спроб. Спробуйте через 0:30"))
}
