package org.bigblackowl.debttracker.ui.screens.auth

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Phone
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.CircularWavyProgressIndicator
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Devices.DESKTOP
import androidx.compose.ui.tooling.preview.Preview
import androidx.lifecycle.compose.LifecycleResumeEffect
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import debt_tracker.sharedui.generated.resources.Res
import debt_tracker.sharedui.generated.resources.ic_github_logo
import debt_tracker.sharedui.generated.resources.ic_google_logo
import org.bigblackowl.debttracker.BuildConfig
import org.bigblackowl.debttracker.core.auth.SocialProvider
import org.bigblackowl.debttracker.core.auth.rememberGithubSignInState
import org.bigblackowl.debttracker.core.auth.rememberGoogleSignInState
import org.bigblackowl.debttracker.core.auth.toSocialOutcome
import org.bigblackowl.debttracker.core.i18n.LocalStrings
import org.bigblackowl.debttracker.core.media.PickedImage
import org.bigblackowl.debttracker.core.media.rememberImagePicker
import org.bigblackowl.debttracker.domain.validation.isPhonePasteRelevant
import org.bigblackowl.debttracker.domain.validation.isValidEmail
import org.bigblackowl.debttracker.domain.validation.isValidFullName
import org.bigblackowl.debttracker.domain.validation.sanitizePhoneInput
import org.bigblackowl.debttracker.preview.DebtTrackerPreview
import org.bigblackowl.debttracker.theme.Dimens
import org.bigblackowl.debttracker.ui.components.AccountAvatar
import org.bigblackowl.debttracker.ui.components.appbar.BackTopAppBar
import org.bigblackowl.debttracker.ui.components.button.LoadingButton
import org.bigblackowl.debttracker.ui.components.button.OutlinedButton
import org.bigblackowl.debttracker.ui.components.button.TextButton
import org.bigblackowl.debttracker.ui.components.form.PasswordField
import org.bigblackowl.debttracker.ui.components.form.PasteableOutlinedTextField
import org.bigblackowl.debttracker.ui.components.form.UkrainianPhoneInputTransformation
import org.bigblackowl.debttracker.ui.components.form.UkrainianPhoneOutputTransformation
import org.bigblackowl.debttracker.ui.components.form.rememberClipboardText
import org.bigblackowl.debttracker.ui.components.text.BodyText
import org.bigblackowl.debttracker.ui.components.text.CaptionText
import org.jetbrains.compose.resources.painterResource
import org.koin.compose.viewmodel.koinViewModel

/**
 * Account+Sync (spec §1.1) — email/password via supabase-kt Auth (sign up also collects
 * name/optional avatar+phone), code-based password reset, and Google/GitHub via KMPAuth.
 */
@Composable
fun AuthScreen(
    onBack: () -> Unit,
    onAuthenticated: () -> Unit,
    showBackButton: Boolean = true,
    viewModel: AuthViewModel = koinViewModel(),
) {
    val state by viewModel.state.collectAsStateWithLifecycle()

    // KMPAuth's sign-in states are composables, so they live here; the VM gates them via
    // AuthEffect.LaunchSocialSignIn and reduces their outcome.
    val googleSignIn = rememberGoogleSignInState { result ->
        viewModel.onIntent(AuthIntent.SocialSignInFinished(SocialProvider.GOOGLE, result.toSocialOutcome()))
    }
    val githubSignIn = rememberGithubSignInState { result ->
        viewModel.onIntent(AuthIntent.SocialSignInFinished(SocialProvider.GITHUB, result.toSocialOutcome()))
    }

    LifecycleResumeEffect(Unit) {
        viewModel.onIntent(AuthIntent.AppResumed)
        onPauseOrDispose {}
    }

    LaunchedEffect(Unit) {
        viewModel.effects.collect { effect ->
            when (effect) {
                AuthEffect.Success -> onAuthenticated()
                is AuthEffect.LaunchSocialSignIn -> when (effect.provider) {
                    SocialProvider.GOOGLE -> googleSignIn.launch()
                    SocialProvider.GITHUB -> githubSignIn.launch()
                }
            }
        }
    }

    AuthContent(
        state = state,
        onBack = onBack,
        showBackButton = showBackButton,
        onAvatarPicked = { viewModel.onIntent(AuthIntent.AvatarPicked(it)) },
        onFullNameChange = { viewModel.onIntent(AuthIntent.FullNameChanged(it)) },
        onEmailChange = { viewModel.onIntent(AuthIntent.EmailChanged(it)) },
        onPasswordChange = { viewModel.onIntent(AuthIntent.PasswordChanged(it)) },
        onConfirmPasswordChange = { viewModel.onIntent(AuthIntent.ConfirmPasswordChanged(it)) },
        onPhoneChange = { viewModel.onIntent(AuthIntent.PhoneChanged(sanitizePhoneInput(it))) },
        onSwitchToSignUp = { viewModel.onIntent(AuthIntent.SwitchToSignUp) },
        onSubmit = { viewModel.onIntent(AuthIntent.Submit) },
        onSocialSignIn = { viewModel.onIntent(AuthIntent.SocialSignIn(it)) },
        onForgotPassword = { viewModel.onIntent(AuthIntent.OpenPasswordReset) },
        onToggleMode = { viewModel.onIntent(AuthIntent.ToggleMode) },
        resetActions = PasswordResetActions(
            onEmailChange = { viewModel.onIntent(AuthIntent.ResetEmailChanged(it)) },
            onCodeChange = { viewModel.onIntent(AuthIntent.ResetCodeChanged(it)) },
            onNewPasswordChange = { viewModel.onIntent(AuthIntent.ResetNewPasswordChanged(it)) },
            onSendCode = { viewModel.onIntent(AuthIntent.SendResetCode) },
            onConfirm = { viewModel.onIntent(AuthIntent.ConfirmPasswordReset) },
            onDismiss = { viewModel.onIntent(AuthIntent.DismissPasswordReset) },
        ),
    )
}

@Composable
private fun AuthContent(
    state: AuthState,
    onBack: () -> Unit,
    showBackButton: Boolean,
    onAvatarPicked: (PickedImage) -> Unit,
    onFullNameChange: (String) -> Unit,
    onEmailChange: (String) -> Unit,
    onPasswordChange: (String) -> Unit,
    onConfirmPasswordChange: (String) -> Unit,
    onPhoneChange: (String) -> Unit,
    onSwitchToSignUp: () -> Unit,
    onSubmit: () -> Unit,
    onSocialSignIn: (SocialProvider) -> Unit,
    onForgotPassword: () -> Unit,
    onToggleMode: () -> Unit,
    resetActions: PasswordResetActions,
) {
    state.passwordReset?.let { PasswordResetDialog(state = it, actions = resetActions) }

    val snackbarHostState = remember { SnackbarHostState() }
    val strings = LocalStrings.current
    val imagePicker = rememberImagePicker()

    val fullNameFocusRequester = remember { FocusRequester() }
    val emailFocusRequester = remember { FocusRequester() }
    val passwordFocusRequester = remember { FocusRequester() }
    val confirmPasswordFocusRequester = remember { FocusRequester() }
    val phoneFocusRequester = remember { FocusRequester() }
    val clipboardText by rememberClipboardText()

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = if (state.isSignUpMode) strings.auth.titleSignUp else strings.auth.titleSignIn,
                onBack = if (showBackButton) onBack else null,
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier.fillMaxSize().padding(padding).imePadding()
                .verticalScroll(rememberScrollState()).padding(Dimens.Spacing.lg),
            verticalArrangement = Arrangement.Center,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.width(Dimens.contentMaxWidth),
                verticalArrangement = Arrangement.spacedBy(Dimens.Spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {

                SignUpOnlyFields(visible = state.isSignUpMode) {
                    AccountAvatar(
                        localImageBytes = state.avatarPicked?.bytes,
                        onEditClick = {
                            imagePicker.pickImage { picked ->
                                if (picked == null) return@pickImage
                                onAvatarPicked(picked)
                            }
                        },
                    )

                    PasteableOutlinedTextField(
                        value = state.fullName,
                        onValueChange = { onFullNameChange(it) },
                        label = strings.fullName,
                        clipboardText = clipboardText,
                        isPasteRelevant = ::isValidFullName,
                        modifier = Modifier.focusRequester(fullNameFocusRequester).testTag("auth_fullNameField"),
                        isError = state.fullNameError != null,
                        supportingText = state.fullNameError,
                        leadingIcon = { Icon(Icons.Filled.Person, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
                        keyboardActions = KeyboardActions(onNext = { emailFocusRequester.requestFocus() }),
                    )
                }

                PasteableOutlinedTextField(
                    value = state.email,
                    onValueChange = {
                        onEmailChange(it)
                    },
                    label = strings.auth.email,
                    clipboardText = clipboardText,
                    isPasteRelevant = ::isValidEmail,
                    modifier = Modifier
                        .focusRequester(emailFocusRequester)
                        .semantics { contentType = ContentType.Username }
                        .testTag("auth_emailField"),
                    keyboardOptions = KeyboardOptions(
                        keyboardType = KeyboardType.Email,
                        imeAction = ImeAction.Next,
                    ),
                    keyboardActions = KeyboardActions(
                        onNext = { passwordFocusRequester.requestFocus() },
                    ),
                )

                PasswordField(
                    value = state.password,
                    onValueChange = onPasswordChange,
                    label = strings.auth.password,
                    imeAction = if (state.isSignUpMode) ImeAction.Next else ImeAction.Done,
                    onImeAction = {
                        if (state.isSignUpMode) {
                            confirmPasswordFocusRequester.requestFocus()
                        } else if (!state.isLoading) {
                            onSubmit()
                        }
                    },
                    isError = state.error != null || state.passwordError != null,
                    supportingText = state.passwordError ?: state.error,
                    contentType = if (state.isSignUpMode) ContentType.NewPassword else ContentType.Password,
                    toggleTestTag = "auth_togglePasswordVisibilityButton",
                    modifier = Modifier
                        .fillMaxWidth()
                        .focusRequester(passwordFocusRequester)
                        .testTag("auth_passwordField"),
                )

                AnimatedVisibility(visible = !state.isSignUpMode) {
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                        TextButton(
                            onClick = { onForgotPassword() },
                            enabled = !state.isBusy,
                            modifier = Modifier.testTag("auth_forgotPasswordButton"),
                        ) {
                            Text(strings.authExtra.forgotPassword)
                        }
                    }
                }

                // After a failed sign-in — Supabase Auth can't tell an unknown email from a wrong
                // password (anti-enumeration), so this covers both by inviting the user to register.
                AnimatedVisibility(visible = state.offerRegistration && !state.isSignUpMode) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.Center,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        BodyText(strings.authExtra.offerSignUpPrompt)
                        TextButton(onClick = { onSwitchToSignUp() }, modifier = Modifier.testTag("auth_offerSignUpButton")) {
                            Text(strings.authExtra.offerSignUpAction)
                        }
                    }
                }

                SignUpOnlyFields(visible = state.isSignUpMode) {
                    PasswordField(
                        value = state.confirmPassword,
                        onValueChange = onConfirmPasswordChange,
                        label = strings.auth.confirmPassword,
                        imeAction = ImeAction.Next,
                        onImeAction = { phoneFocusRequester.requestFocus() },
                        isError = state.confirmPasswordError != null,
                        supportingText = state.confirmPasswordError,
                        contentType = ContentType.NewPassword,
                        modifier = Modifier
                            .fillMaxWidth()
                            .focusRequester(confirmPasswordFocusRequester)
                            .testTag("auth_confirmPasswordField"),
                    )

                    PasteableOutlinedTextField(
                        value = state.phone,
                        onValueChange = { onPhoneChange(it) },
                        label = strings.phone,
                        clipboardText = clipboardText,
                        isPasteRelevant = ::isPhonePasteRelevant,
                        modifier = Modifier.focusRequester(phoneFocusRequester).semantics { contentType = ContentType.PhoneNumber }.testTag("auth_phoneField"),
                        leadingIcon = { Icon(Icons.Filled.Phone, contentDescription = null) },
                        keyboardOptions = KeyboardOptions(
                            keyboardType = KeyboardType.Phone,
                            imeAction = ImeAction.Done,
                        ),
                        keyboardActions = KeyboardActions(
                            onDone = {
                                if (!state.isLoading) {
                                    onSubmit()
                                }
                            },
                        ),
                        inputTransformation = UkrainianPhoneInputTransformation,
                        outputTransformation = UkrainianPhoneOutputTransformation,
                    )
                }

                Spacer(Modifier.height(Dimens.Spacing.xl))
                LoadingButton(
                    onClick = { onSubmit() },
                    isLoading = state.isLoading,
                    enabled = state.socialLoading == null || state.password.isNotBlank() || state.email.isNotBlank(),
                    modifier = Modifier.fillMaxWidth(.8f).testTag("auth_submitButton"),
                    label = { Text(if (state.isSignUpMode) strings.auth.submitSignUp else strings.auth.submitSignIn) },
                )

                @Suppress("SimplifyBooleanWithConstants")
                if (BuildConfig.GOOGLE_SIGN_IN_ENABLED || BuildConfig.GITHUB_SIGN_IN_ENABLED) {
                    Row(
                        modifier = Modifier.fillMaxWidth(.8f).padding(vertical = Dimens.Spacing.sm),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing.md),
                    ) {
                        HorizontalDivider(modifier = Modifier.weight(1f))
                        BodyText(strings.authExtra.divider)
                        HorizontalDivider(modifier = Modifier.weight(1f))
                    }
                    if (BuildConfig.GOOGLE_SIGN_IN_ENABLED) {
                        SocialSignInButton(
                            label = strings.authExtra.continueWithGoogle,
                            loading = state.socialLoading == SocialProvider.GOOGLE,
                            enabled = !state.isBusy,
                            onClick = { onSocialSignIn(SocialProvider.GOOGLE) },
                            modifier = Modifier.testTag("auth_googleSignInButton"),
                        ) {
                            Image(
                                painter = painterResource(Res.drawable.ic_google_logo),
                                contentDescription = null,
                                modifier = Modifier.size(Dimens.IconSize.sm),
                            )
                        }
                    }
                    if (BuildConfig.GITHUB_SIGN_IN_ENABLED) {
                        SocialSignInButton(
                            label = strings.authExtra.continueWithGithub,
                            loading = state.socialLoading == SocialProvider.GITHUB,
                            enabled = !state.isBusy,
                            onClick = { onSocialSignIn(SocialProvider.GITHUB) },
                            modifier = Modifier.testTag("auth_githubSignInButton"),
                        ) {
                            Icon(
                                painter = painterResource(Res.drawable.ic_github_logo),
                                contentDescription = null,
                                modifier = Modifier.size(Dimens.IconSize.sm),
                            )
                        }
                    }

                    val socialError = state.socialError
                    AnimatedVisibility(visible = socialError != null) {
                        CaptionText(
                            text = socialError.orEmpty(),
                            color = MaterialTheme.colorScheme.error,
                            modifier = Modifier.fillMaxWidth(.8f).padding(top = Dimens.Spacing.sm),
                        )
                    }
                }

                TextButton(onClick = { onToggleMode() }, modifier = Modifier.testTag("auth_toggleModeButton")) {
                    Text(if (state.isSignUpMode) strings.auth.toggleToSignIn else strings.auth.toggleToSignUp)
                }
            }
        }
    }
}

/** Outlined "Continue with …" button: provider logo + label, or a spinner while that provider's flow runs. */
@Composable
private fun SocialSignInButton(
    label: String,
    loading: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    logo: @Composable () -> Unit,
) {
    OutlinedButton(onClick = onClick, enabled = enabled, modifier = modifier.fillMaxWidth(.8f)) {
        if (loading) {
            CircularWavyProgressIndicator(modifier = Modifier.size(Dimens.IconSize.sm))
        } else {
            logo()
            Spacer(Modifier.width(Dimens.Spacing.md))
            Text(label)
        }
    }
}

/** Callbacks of [PasswordResetDialog] — grouped so [AuthContent]'s signature stays readable. */
private data class PasswordResetActions(
    val onEmailChange: (String) -> Unit = {},
    val onCodeChange: (String) -> Unit = {},
    val onNewPasswordChange: (String) -> Unit = {},
    val onSendCode: () -> Unit = {},
    val onConfirm: () -> Unit = {},
    val onDismiss: () -> Unit = {},
)

/**
 * "Forgot password?" — step 1 asks for the email and sends a one-time code; step 2 takes that code
 * plus a new password. Code-based so it works identically on every platform (no deep link needed).
 */
@Composable
private fun PasswordResetDialog(state: PasswordResetState, actions: PasswordResetActions) {
    val strings = LocalStrings.current

    AlertDialog(
        onDismissRequest = { if (!state.isLoading) actions.onDismiss() },
        title = { Text(strings.authExtra.resetTitle) },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(Dimens.Spacing.md)) {
                BodyText(
                    if (state.codeSent) strings.authExtra.resetCodeSent(state.email) else strings.authExtra.resetBody,
                    style = MaterialTheme.typography.bodyMedium,
                )
                if (!state.codeSent) {
                    OutlinedTextField(
                        value = state.email,
                        onValueChange = actions.onEmailChange,
                        label = { Text(strings.auth.email) },
                        singleLine = true,
                        enabled = !state.isLoading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email, imeAction = ImeAction.Send),
                        keyboardActions = KeyboardActions(onSend = { actions.onSendCode() }),
                        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.EmailAddress }.testTag("authReset_emailField"),
                    )
                } else {
                    OutlinedTextField(
                        value = state.code,
                        onValueChange = actions.onCodeChange,
                        label = { Text(strings.authExtra.resetCode) },
                        singleLine = true,
                        enabled = !state.isLoading,
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword, imeAction = ImeAction.Next),
                        modifier = Modifier.fillMaxWidth().semantics { contentType = ContentType.SmsOtpCode }.testTag("authReset_codeField"),
                    )
                    PasswordField(
                        value = state.newPassword,
                        onValueChange = actions.onNewPasswordChange,
                        label = strings.authExtra.newPassword,
                        enabled = !state.isLoading,
                        onImeAction = { actions.onConfirm() },
                        contentType = ContentType.NewPassword,
                        modifier = Modifier.fillMaxWidth().testTag("authReset_newPasswordField"),
                    )
                }
                state.error?.let { CaptionText(it, color = MaterialTheme.colorScheme.error) }
            }
        },
        confirmButton = {
            LoadingButton(
                onClick = { if (state.codeSent) actions.onConfirm() else actions.onSendCode() },
                isLoading = state.isLoading,
                modifier = Modifier.testTag("authReset_confirmButton"),
                label = { Text(if (state.codeSent) strings.authExtra.resetSave else strings.authExtra.resetSendCode) },
            )
        },
        dismissButton = {
            TextButton(onClick = actions.onDismiss, enabled = !state.isLoading) { Text(strings.cancel) }
        },
    )
}

/** Wraps the sign-up-only fields shared by both halves of the form (around the always-visible password field). */
@Composable
private fun SignUpOnlyFields(visible: Boolean, content: @Composable ColumnScope.() -> Unit) {
    AnimatedVisibility(visible = visible) {
        Column(
            verticalArrangement = Arrangement.spacedBy(Dimens.Spacing.md),
            horizontalAlignment = Alignment.CenterHorizontally,
            content = content,
        )
    }
}

@Composable
private fun Preview(state: AuthState) = AuthContent(
    state = state,
    onBack = {},
    showBackButton = true,
    onAvatarPicked = {},
    onFullNameChange = {},
    onEmailChange = {},
    onPasswordChange = {},
    onConfirmPasswordChange = {},
    onPhoneChange = {},
    onSwitchToSignUp = {},
    onSubmit = {},
    onSocialSignIn = {},
    onForgotPassword = {},
    resetActions = PasswordResetActions(),
    onToggleMode = {},
)

@Preview
@Composable
private fun AuthScreenLightPhonePreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthState())
}

@Preview
@Composable
private fun AuthScreenDarkPhonePreview() = DebtTrackerPreview(darkTheme = true) {
    Preview(AuthState(isSignUpMode = true))
}

@Preview(device = DESKTOP)
@Composable
private fun AuthScreenLightDesktopPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthState())
}

@Preview(device = DESKTOP)
@Composable
private fun AuthScreenDarkDesktopPreview() = DebtTrackerPreview(darkTheme = true) {
    Preview(AuthState(isSignUpMode = true))
}

@Preview
@Composable
private fun AuthScreenErrorPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthState(email = "test@example.com", error = "Невірний email або пароль", offerRegistration = true))
}

@Preview
@Composable
private fun AuthScreenLoadingPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthState(email = "test@example.com", isLoading = true))
}

@Preview
@Composable
private fun AuthScreenSignUpErrorsPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(
        AuthState(
            isSignUpMode = true,
            fullNameError = "Введіть ім'я",
            passwordError = "Пароль закороткий",
            confirmPasswordError = "Паролі не збігаються",
        ),
    )
}

@Preview
@Composable
private fun AuthScreenSocialLoadingPreview() = DebtTrackerPreview(darkTheme = true) {
    Preview(AuthState(socialLoading = SocialProvider.GITHUB, socialError = null))
}

@Preview
@Composable
private fun AuthScreenSocialErrorPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthState(socialError = "Не вдалося увійти"))
}

@Preview
@Composable
private fun AuthScreenResetEmailPreview() = DebtTrackerPreview(darkTheme = false) {
    Preview(AuthState(passwordReset = PasswordResetState(email = "test@example.com")))
}

@Preview
@Composable
private fun AuthScreenResetCodePreview() = DebtTrackerPreview(darkTheme = true) {
    Preview(
        AuthState(
            passwordReset = PasswordResetState(email = "test@example.com", codeSent = true, code = "1234", error = "Невірний або прострочений код"),
        ),
    )
}
