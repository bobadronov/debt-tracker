package org.bigblackowl.debttracker.ui.components.form

import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.KeyboardActionHandler
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Icon
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import org.bigblackowl.debttracker.core.i18n.LocalStrings
import org.bigblackowl.debttracker.ui.components.button.IconButton

/**
 * Password input on top of Material3's [OutlinedSecureTextField] (the `TextFieldState`-based
 * replacement for `OutlinedTextField` + `PasswordVisualTransformation`), with a show/hide toggle.
 *
 * Keeps the String-in/String-out API of the MVI screens: [value] stays the source of truth in the
 * ViewModel and is mirrored into the internal `TextFieldState` (e.g. when the VM clears it), while
 * user edits flow back through [onValueChange].
 */
@Composable
fun PasswordField(
    value: String,
    onValueChange: (String) -> Unit,
    label: String,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
    isError: Boolean = false,
    supportingText: String? = null,
    imeAction: ImeAction = ImeAction.Done,
    onImeAction: (() -> Unit)? = null,
    contentType: ContentType = ContentType.Password,
    toggleTestTag: String? = null,
) {
    val strings = LocalStrings.current
    val state = rememberSyncedTextFieldState(value, onValueChange)
    var visible by remember { mutableStateOf(false) }

    OutlinedSecureTextField(
        state = state,
        modifier = modifier.semantics { this.contentType = contentType },
        enabled = enabled,
        label = { Text(label) },
        isError = isError,
        supportingText = supportingText?.let { { Text(it) } },
        textObfuscationMode = if (visible) TextObfuscationMode.Visible else TextObfuscationMode.RevealLastTyped,
        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Password, imeAction = imeAction),
        onKeyboardAction = onImeAction?.let { action -> KeyboardActionHandler { action() } },
        trailingIcon = {
            IconButton(
                onClick = { visible = !visible },
                modifier = if (toggleTestTag != null) Modifier.testTag(toggleTestTag) else Modifier,
            ) {
                Icon(
                    imageVector = if (visible) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                    contentDescription = if (visible) strings.auth.hidePassword else strings.auth.showPassword,
                )
            }
        },
    )
}
