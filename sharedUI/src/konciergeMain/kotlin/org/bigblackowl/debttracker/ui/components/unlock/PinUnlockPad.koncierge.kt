package org.bigblackowl.debttracker.ui.components.unlock

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.style.TextAlign
import com.ucasoft.koncierge.AuthScreen
import debt_tracker.sharedui.generated.resources.Res
import debt_tracker.sharedui.generated.resources.ic_app_logo
import org.bigblackowl.debttracker.core.i18n.LocalStrings
import org.bigblackowl.debttracker.theme.Dimens
import org.bigblackowl.debttracker.theme.debtAccentColors
import org.bigblackowl.debttracker.ui.components.text.BodyText
import org.bigblackowl.debttracker.ui.components.text.CaptionText
import org.bigblackowl.debttracker.ui.components.text.HeadingText
import org.jetbrains.compose.resources.painterResource

/**
 * Koncierge's PIN keypad screen (dots + 3×4 keypad with a fingerprint key, side-by-side layout on wide
 * windows). Verification and lockout stay in `AuthGateViewModel`, so the keypad-only `AuthScreen`
 * overload is used rather than the one that verifies by itself.
 */
@Composable
actual fun PinUnlockPad(
    title: String,
    subtitle: String,
    message: String?,
    enabled: Boolean,
    showBiometric: Boolean,
    onPinEntered: (String) -> Unit,
    onBiometric: () -> Unit,
) {
    val strings = LocalStrings.current
    Surface(modifier = Modifier.fillMaxSize(), color = MaterialTheme.colorScheme.surface) {
        AuthScreen(
            modifier = Modifier.safeDrawingPadding().testTag("authGate_pinPad"),
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    Image(
                        painter = painterResource(Res.drawable.ic_app_logo),
                        contentDescription = null,
                        modifier = Modifier.size(Dimens.IconSize.xl).clip(RoundedCornerShape(Dimens.Radius.lg)),
                    )
                    Spacer(Modifier.height(Dimens.Spacing.lg))
                    HeadingText(title, style = MaterialTheme.typography.headlineSmall, textAlign = TextAlign.Center)
                }
            },
            description = { CaptionText(strings.authGate.biometricUnlockReason, style = MaterialTheme.typography.bodyMedium) },
            invitation = { BodyText(subtitle, style = MaterialTheme.typography.titleMedium, textAlign = TextAlign.Center) },
            supportingContent = {
                BodyText(
                    message.orEmpty(),
                    color = MaterialTheme.debtAccentColors.debt,
                    textAlign = TextAlign.Center,
                    modifier = Modifier.padding(Dimens.Spacing.lg),
                )
            },
            pinLength = PIN_LENGTH,
            showBiometry = showBiometric,
            onPinCodeEntered = { pin -> if (enabled) onPinEntered(pin) },
            onBiometryRequested = onBiometric,
        )
    }
}
