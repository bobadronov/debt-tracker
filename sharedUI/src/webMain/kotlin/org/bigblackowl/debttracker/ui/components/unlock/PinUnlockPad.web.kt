package org.bigblackowl.debttracker.ui.components.unlock

import androidx.compose.runtime.Composable

/** Web never shows the AuthGate (see AuthGateScreen) — the shared fallback pad only satisfies the expect. */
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
