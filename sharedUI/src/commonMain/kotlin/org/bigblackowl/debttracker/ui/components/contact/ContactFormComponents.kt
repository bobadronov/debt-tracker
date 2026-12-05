package org.bigblackowl.debttracker.ui.components.contact

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.CallMade
import androidx.compose.material.icons.automirrored.filled.CallReceived
import androidx.compose.material.icons.filled.Contacts
import androidx.compose.material.icons.filled.QrCodeScanner
import androidx.compose.material3.Icon
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SegmentedButton
import androidx.compose.material3.SegmentedButtonDefaults
import androidx.compose.material3.SingleChoiceSegmentedButtonRow
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.autofill.ContentType
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.contentType
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.tooling.preview.Devices.DESKTOP
import androidx.compose.ui.tooling.preview.Preview
import org.bigblackowl.debttracker.core.i18n.LocalStrings
import org.bigblackowl.debttracker.domain.model.ContactSuggestion
import org.bigblackowl.debttracker.domain.model.Currency
import org.bigblackowl.debttracker.domain.model.DebtDirection
import org.bigblackowl.debttracker.domain.model.PaymentMethod
import org.bigblackowl.debttracker.domain.model.ProfileSuggestion
import org.bigblackowl.debttracker.domain.model.ScannedContact
import org.bigblackowl.debttracker.domain.validation.isPhonePasteRelevant
import org.bigblackowl.debttracker.domain.validation.isValidAmountText
import org.bigblackowl.debttracker.domain.validation.isValidEmail
import org.bigblackowl.debttracker.domain.validation.isValidFullName
import org.bigblackowl.debttracker.preview.DebtTrackerPreview
import org.bigblackowl.debttracker.theme.Dimens
import org.bigblackowl.debttracker.ui.components.EntityAvatar
import org.bigblackowl.debttracker.ui.components.appbar.BackTopAppBar
import org.bigblackowl.debttracker.ui.components.button.IconButton
import org.bigblackowl.debttracker.ui.components.button.LoadingButton
import org.bigblackowl.debttracker.ui.components.form.CurrencyDropdownField
import org.bigblackowl.debttracker.ui.components.form.DueReminderField
import org.bigblackowl.debttracker.ui.components.form.PasteableOutlinedTextField
import org.bigblackowl.debttracker.ui.components.form.PaymentMethodChipRow
import org.bigblackowl.debttracker.ui.components.form.UkrainianPhoneInputTransformation
import org.bigblackowl.debttracker.ui.components.form.UkrainianPhoneOutputTransformation
import org.bigblackowl.debttracker.ui.components.form.rememberClipboardText

/**
 * Create form used by the merged AddEditContactScreen (spec §4.1). Supplies the fields and layout;
 * the screen passes its own state values and intent-dispatching callbacks, and (optionally) a
 * [direction] toggle that decides whether Save creates a debtor or a creditor.
 */
@Composable
fun AddEditContactForm(
    title: String,
    onDone: () -> Unit,
    snackbarHostState: SnackbarHostState,
    /** Editing an existing contact: only personal data (name/phone/email/reminder) is shown —
     * the opening-amount field, payment-method row, comment and currency are hidden (comment and
     * currency belong to the debt itself, not the contact, and the amount/method only ever
     * seeded the first transaction). */
    isEditMode: Boolean = false,
    /** Non-null shows the "owes me / I owe" segmented toggle at the top of the form. */
    direction: DebtDirection? = null,
    onDirectionChange: (DebtDirection) -> Unit = {},
    /** Shown in the header avatar next to [fullName] — the profile-lookup / picked-contact photo. */
    avatarUrl: String? = null,
    fullName: String,
    onFullNameChange: (String) -> Unit,
    fullNameError: String?,
    nameSuggestions: List<ContactSuggestion>,
    onSelectNameSuggestion: (ContactSuggestion) -> Unit,
    phone: String,
    onPhoneChange: (String) -> Unit,
    email: String,
    onEmailChange: (String) -> Unit,
    profileSuggestions: List<ProfileSuggestion>,
    onApplySuggestion: (ProfileSuggestion) -> Unit,
    onDismissSuggestion: () -> Unit,
    comment: String,
    onCommentChange: (String) -> Unit,
    initialAmountLabel: String,
    initialAmountText: String,
    onInitialAmountChange: (String) -> Unit,
    amountError: String?,
    currency: Currency,
    onCurrencyChange: (Currency) -> Unit,
    method: PaymentMethod,
    onMethodChange: (PaymentMethod) -> Unit,
    dueDate: kotlin.time.Instant? = null,
    onDueDateChange: (kotlin.time.Instant?) -> Unit = {},
    reminderLeadDays: Set<Int> = emptySet(),
    onToggleReminderLead: (Int) -> Unit = {},
    isSaving: Boolean,
    onSave: () -> Unit,
    /** Non-null shows a QR-scan action in the top bar (camera on Android/iOS, a local-file picker
     * on Desktop/Web — see QR_SCAN_CAPABLE_PLATFORMS); fires with the decoded contact instead of
     * navigating anywhere. */
    onScannedContact: ((ScannedContact) -> Unit)? = null,
    /** Non-null shows a "pick from phone contacts" action in the top bar (Android only for now). */
    onPickPhoneContact: (() -> Unit)? = null,
) {
    val strings = LocalStrings.current
    val clipboardText by rememberClipboardText()
    var showScanner by remember { mutableStateOf(false) }

    Scaffold(
        topBar = {
            BackTopAppBar(
                title = title,
                onBack = onDone,
                actions = {
                    onPickPhoneContact?.let {
                        IconButton(
                            onClick = it,
                            tooltip = strings.contactPicker.fromPhoneContacts,
                            modifier = Modifier.testTag("addEditContact_pickPhoneContactButton"),
                        ) {
                            Icon(Icons.Filled.Contacts, contentDescription = strings.contactPicker.fromPhoneContacts)
                        }
                    }
                    onScannedContact?.let {
                        IconButton(onClick = { showScanner = true }, tooltip = strings.qr.hubScanTab, modifier = Modifier.testTag("addEditContact_scanButton")) {
                            Icon(Icons.Filled.QrCodeScanner, contentDescription = strings.qr.hubScanTab)
                        }
                    }
                },
            )
        },
        snackbarHost = { SnackbarHost(snackbarHostState) },
    ) { padding ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(padding)
                .imePadding()
                .padding(Dimens.Spacing.lg)
                .verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.SpaceBetween,
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Column(
                modifier = Modifier.width(Dimens.contentMaxWidth),
                verticalArrangement = Arrangement.spacedBy(Dimens.Spacing.md),
                horizontalAlignment = Alignment.CenterHorizontally,
            ) {
                if (direction != null) {
                    SingleChoiceSegmentedButtonRow(modifier = Modifier.fillMaxWidth()) {
                        SegmentedButton(
                            selected = direction == DebtDirection.DEBTOR,
                            onClick = { onDirectionChange(DebtDirection.DEBTOR) },
                            shape = SegmentedButtonDefaults.itemShape(index = 0, count = 2),
                            icon = { Icon(Icons.AutoMirrored.Filled.CallReceived, contentDescription = null) },
                            modifier = Modifier.testTag("addEditContact_debtorDirectionButton"),
                        ) { Text(strings.home.tabDebtors) }
                        SegmentedButton(
                            selected = direction == DebtDirection.CREDITOR,
                            onClick = { onDirectionChange(DebtDirection.CREDITOR) },
                            shape = SegmentedButtonDefaults.itemShape(index = 1, count = 2),
                            icon = { Icon(Icons.AutoMirrored.Filled.CallMade, contentDescription = null) },
                            modifier = Modifier.testTag("addEditContact_creditorDirectionButton"),
                        ) { Text(strings.home.tabCreditors) }
                    }
                }
                EntityAvatar(
                    id = fullName.ifBlank { "?" },
                    name = fullName,
                    avatarUrl = avatarUrl,
                    size = Dimens.IconSize.xl,
                )
                PasteableOutlinedTextField(
                    value = fullName,
                    onValueChange = onFullNameChange,
                    label = strings.fullName,
                    clipboardText = clipboardText,
                    isPasteRelevant = ::isValidFullName,
                    placeholder = strings.fullNamePlaceholder,
                    isError = fullNameError != null,
                    supportingText = fullNameError,
                    modifier = Modifier.testTag("addEditContact_nameField"),
                )
                ContactSuggestionsList(
                    suggestions = nameSuggestions,
                    onSelect = onSelectNameSuggestion,
                )
                PasteableOutlinedTextField(
                    value = phone,
                    onValueChange = onPhoneChange,
                    label = strings.phone,
                    clipboardText = clipboardText,
                    isPasteRelevant = ::isPhonePasteRelevant,
                    modifier = Modifier.semantics { contentType = ContentType.PhoneNumber }.testTag("addEditContact_phoneField"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                    inputTransformation = UkrainianPhoneInputTransformation,
                    outputTransformation = UkrainianPhoneOutputTransformation,
                )
                PasteableOutlinedTextField(
                    value = email,
                    onValueChange = onEmailChange,
                    label = strings.email,
                    clipboardText = clipboardText,
                    isPasteRelevant = ::isValidEmail,
                    modifier = Modifier.semantics { contentType = ContentType.EmailAddress }.testTag("addEditContact_emailField"),
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Email),
                )
                profileSuggestions.forEach { suggestion ->
                    ProfileSuggestionCard(
                        suggestion = suggestion,
                        onUse = { onApplySuggestion(suggestion) },
                        onDismiss = onDismissSuggestion,
                    )
                }
                if (!isEditMode) {
                    PasteableOutlinedTextField(
                        value = comment,
                        onValueChange = onCommentChange,
                        label = strings.comment,
                        clipboardText = clipboardText,
                        isPasteRelevant = { it.trim().length in 1..500 },
                        modifier = Modifier.testTag("addEditContact_commentField"),
                    )
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.spacedBy(Dimens.Spacing.xs),
                    ) {
                        PasteableOutlinedTextField(
                            value = initialAmountText,
                            onValueChange = onInitialAmountChange,
                            label = initialAmountLabel,
                            clipboardText = clipboardText,
                            isPasteRelevant = ::isValidAmountText,
                            modifier = Modifier.weight(1f).testTag("addEditContact_amountField"),
                            isError = amountError != null,
                            supportingText = amountError,
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            onPaste = onInitialAmountChange,
                        )
                        CurrencyDropdownField(
                            selectedCurrency = currency,
                            onSelect = onCurrencyChange,
                            label = strings.currency,
                            modifier = Modifier.weight(.6f).testTag("addEditContact_currencyField"),
                        )
                    }
                    PaymentMethodChipRow(
                        selected = method,
                        onSelect = onMethodChange,
                    )
                    DueReminderField(
                        dueDate = dueDate,
                        onDueDateChange = onDueDateChange,
                        reminderLeadDays = reminderLeadDays,
                        onToggleReminderLead = onToggleReminderLead,
                        modifier = Modifier.testTag("addEditContact_reminderField"),
                    )
                }
            }
            LoadingButton(
                onClick = onSave,
                isLoading = isSaving,
                modifier = Modifier.widthIn(max = Dimens.contentMaxWidth).testTag("addEditContact_saveButton"),
                label = { Text(strings.save) },
            )
        }
    }

    if (showScanner && onScannedContact != null) {
        ContactQrScanOverlay(
            onScanned = { contact ->
                showScanner = false
                onScannedContact(contact)
            },
            onClose = { showScanner = false },
        )
    }
}

@Composable
private fun AddEditContactFormSample() {
    var fullName by remember { mutableStateOf("") }
    var phone by remember { mutableStateOf("976651807") }
    var email by remember { mutableStateOf("") }
    var comment by remember { mutableStateOf("") }
    var amount by remember { mutableStateOf("") }
    var currency by remember { mutableStateOf(Currency.UAH) }
    var method by remember { mutableStateOf(PaymentMethod.CASH) }
    var direction by remember { mutableStateOf(DebtDirection.DEBTOR) }
    val snackbarHostState = remember { SnackbarHostState() }

    AddEditContactForm(
        title = "New record",
        onDone = {},
        isEditMode = true,
        snackbarHostState = snackbarHostState,
        direction = direction,
        onDirectionChange = { direction = it },
        fullName = fullName,
        onFullNameChange = { fullName = it },
        fullNameError = null,
        nameSuggestions = emptyList(),
        onSelectNameSuggestion = {},
        phone = phone,
        onPhoneChange = { phone = it },
        email = email,
        onEmailChange = { email = it },
        profileSuggestions = emptyList(),
        onApplySuggestion = {},
        onDismissSuggestion = {},
        comment = comment,
        onCommentChange = { comment = it },
        initialAmountLabel = "How much I lent",
        initialAmountText = amount,
        onInitialAmountChange = { amount = it },
        amountError = null,
        currency = currency,
        onCurrencyChange = { currency = it },
        method = method,
        onMethodChange = { method = it },
        isSaving = false,
        onSave = {},
    )
}

@Preview
@Composable
private fun AddEditContactFormLightPhonePreview() = DebtTrackerPreview(darkTheme = false) { AddEditContactFormSample() }

@Preview
@Composable
private fun AddEditContactFormDarkPhonePreview() = DebtTrackerPreview(darkTheme = true) { AddEditContactFormSample() }

@Preview(device = DESKTOP)
@Composable
private fun AddEditContactFormLightDesktopPreview() = DebtTrackerPreview(darkTheme = false) { AddEditContactFormSample() }

@Preview(device = DESKTOP)
@Composable
private fun AddEditContactFormDarkDesktopPreview() = DebtTrackerPreview(darkTheme = true) { AddEditContactFormSample() }
