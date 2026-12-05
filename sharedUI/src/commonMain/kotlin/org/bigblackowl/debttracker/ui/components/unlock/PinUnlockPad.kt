package org.bigblackowl.debttracker.ui.components.unlock

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import kotlinx.coroutines.delay
import org.bigblackowl.debttracker.core.i18n.LocalStrings
import org.bigblackowl.debttracker.theme.Dimens
import org.bigblackowl.debttracker.theme.debtAccentColors
import org.bigblackowl.debttracker.ui.components.button.TextButton
import org.bigblackowl.debttracker.ui.components.text.BodyText
import kotlin.time.Duration.Companion.milliseconds

/**
 * PIN entry for the AuthGate. Android/Desktop render Koncierge's keypad screen (`konciergeMain`);
 * iOS/Web — [DefaultPinUnlockPad] (Koncierge has no iOS target).
 *
 * The pad owns the digits typed so far and calls [onPinEntered] once [PIN_LENGTH] are in, then clears
 * itself. While [enabled] is false (PIN lockout) input is ignored; [message] carries the error /
 * lockout text.
 */
@Composable
expect fun PinUnlockPad(
    title: String,
    subtitle: String,
    message: String?,
    enabled: Boolean,
    showBiometric: Boolean,
    onPinEntered: (String) -> Unit,
    onBiometric: () -> Unit,
)

/** Branded [UnlockScaffold] + [PinCodeField] PIN entry — the iOS/Web [PinUnlockPad]. */
@Composable
internal fun DefaultPinUnlockPad(
    title: String,
    subtitle: String,
    message: String?,
    enabled: Boolean,
    showBiometric: Boolean,
    onPinEntered: (String) -> Unit,
    onBiometric: () -> Unit,
) {
    val strings = LocalStrings.current
    val focusRequester = remember { FocusRequester() }
    var pin by remember { mutableStateOf("") }

    // Grab focus for the hidden PIN text field so its keyboard is ready immediately. Keep retrying:
    // the field isn't always attached on the first frame.
    LaunchedEffect(Unit) {
        repeat(10) {
            runCatching { focusRequester.requestFocus() }.onSuccess { return@LaunchedEffect }
            delay(50.milliseconds)
        }
    }

    UnlockScaffold(title = title, subtitle = subtitle) {
        PinCodeField(
            value = pin,
            onValueChange = { new ->
                if (!enabled) return@PinCodeField
                pin = new
                // Submit the moment the PIN is complete, no extra tap needed.
                if (new.length == PIN_LENGTH) {
                    onPinEntered(new)
                    pin = ""
                }
            },
            focusRequester = focusRequester,
            modifier = Modifier.testTag("authGate_pinField"),
        )
        AnimatedVisibility(
            message != null,
            enter = slideInVertically { -it },
            exit = slideOutVertically { it },
        ) {
            BodyText(
                message.orEmpty(),
                color = MaterialTheme.debtAccentColors.debt,
                textAlign = TextAlign.Center,
            )
        }
        if (showBiometric) {
            Spacer(Modifier.height(Dimens.Spacing.sm))
            TextButton(onClick = onBiometric, modifier = Modifier.testTag("authGate_useBiometricButton")) {
                Text(strings.authGate.useBiometric)
            }
        }
    }
}
