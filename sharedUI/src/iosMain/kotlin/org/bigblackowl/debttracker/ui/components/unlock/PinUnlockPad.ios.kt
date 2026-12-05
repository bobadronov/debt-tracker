package org.bigblackowl.debttracker.ui.components.unlock

import androidx.compose.runtime.Composable

/** Koncierge has no iOS target — the app's own [PinCodeField]-based pad. */
@Composable
actual fun PinUnlockPad(
    title: String,
    subtitle: String,
    message: String?,
    enabled: Boolean,
    showBiometric: Boolean,
    onPinEntered: (String) -> Unit,
    onBiometric: () -> Unit,
) = DefaultPinUnlockPad(title, subtitle, message, enabled, showBiometric, onPinEntered, onBiometric)
