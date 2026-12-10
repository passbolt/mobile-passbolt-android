package com.passbolt.mobile.android.feature.resourceform.main.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.passbolt.mobile.android.core.compose.PassboltTheme
import com.passbolt.mobile.android.core.ui.button.SecondaryIconButton
import com.passbolt.mobile.android.core.ui.header.ItemWithHeader
import com.passbolt.mobile.android.core.ui.section.Section
import com.passbolt.mobile.android.core.ui.text.PasswordInput
import com.passbolt.mobile.android.core.ui.text.TextInput
import com.passbolt.mobile.android.core.ui.textinputfield.StatefulInput.State.Default
import com.passbolt.mobile.android.core.ui.textinputfield.StatefulInput.State.Error
import com.passbolt.mobile.android.feature.resourceform.additionalsecrets.note.NoteValidationError
import com.passbolt.mobile.android.feature.resourceform.additionalsecrets.password.ui.PasswordGenerationInput
import com.passbolt.mobile.android.feature.resourceform.additionalsecrets.pincode.PinCodeValidationError
import com.passbolt.mobile.android.feature.resourceform.additionalsecrets.totp.TotpSecretValidationError
import com.passbolt.mobile.android.feature.resourceform.main.NoteData
import com.passbolt.mobile.android.feature.resourceform.main.PasskeyData
import com.passbolt.mobile.android.feature.resourceform.main.PasswordData
import com.passbolt.mobile.android.feature.resourceform.main.PinCodeData
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.GeneratePassword
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.GeneratePinCode
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.GoToPinCodeAdvancedGeneration
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.GoToTotpMoreSettings
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.NoteChanged
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.OpenAdvancedSecretGeneration
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.PasswordMainUriTextChanged
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.PasswordTextChanged
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.PasswordUsernameTextChanged
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.PinCodeChanged
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.ScanTotp
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.TotpSecretChanged
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.TotpUrlChanged
import com.passbolt.mobile.android.feature.resourceform.main.TotpData
import com.passbolt.mobile.android.feature.resourceform.main.getNoteErrorMessage
import com.passbolt.mobile.android.feature.resourceform.main.getPinCodeErrorMessage
import com.passbolt.mobile.android.feature.resourceform.main.getTotpSecretErrorMessage
import com.passbolt.mobile.android.testtags.composetags.ResourceForm
import com.passbolt.mobile.android.ui.LeadingContentType
import com.passbolt.mobile.android.ui.LeadingContentType.CUSTOM_FIELDS
import com.passbolt.mobile.android.ui.LeadingContentType.PASSKEY
import com.passbolt.mobile.android.ui.LeadingContentType.PASSWORD
import com.passbolt.mobile.android.ui.LeadingContentType.PIN_CODE
import com.passbolt.mobile.android.ui.LeadingContentType.STANDALONE_NOTE
import com.passbolt.mobile.android.ui.LeadingContentType.TOTP
import com.passbolt.mobile.android.ui.PasswordStrength
import com.passbolt.mobile.android.core.localization.R as LocalizationR
import com.passbolt.mobile.android.core.ui.R as CoreUiR

@Composable
internal fun LeadingContent(
    leadingContentType: LeadingContentType?,
    passwordData: PasswordData,
    totpData: TotpData,
    noteData: NoteData,
    pinCodeData: PinCodeData,
    passkeyData: PasskeyData,
    onIntent: (ResourceFormIntent) -> Unit,
) {
    when (leadingContentType) {
        PASSWORD ->
            PasswordSection(
                mainUri = passwordData.mainUri,
                username = passwordData.username,
                password = passwordData.password,
                passwordStrength = passwordData.passwordStrength,
                passwordEntropyBits = passwordData.passwordEntropyBits,
                onIntent = onIntent,
            )
        TOTP ->
            TotpSection(
                totpSecret = totpData.totpSecret,
                totpSecretError = totpData.totpSecretError,
                totpIssuer = totpData.totpIssuer,
                onIntent = onIntent,
            )
        STANDALONE_NOTE ->
            StandaloneNoteSection(
                note = noteData.note,
                noteError = noteData.noteError,
                onIntent = onIntent,
            )
        PIN_CODE ->
            PinCodeLeadingSection(
                pinCode = pinCodeData.pinCode,
                pinCodeError = pinCodeData.pinCodeError,
                onIntent = onIntent,
            )
        PASSKEY ->
            PasskeySection(
                relyingPartyId = passkeyData.relyingPartyId,
                username = passkeyData.username,
                website = passkeyData.website,
                displayName = passkeyData.displayName,
            )
        CUSTOM_FIELDS, null -> {
            // no leading form
        }
    }
}

@Composable
private fun PasswordSection(
    mainUri: String,
    username: String,
    password: String,
    passwordStrength: PasswordStrength,
    passwordEntropyBits: Double,
    onIntent: (ResourceFormIntent) -> Unit,
) {
    Section(title = stringResource(LocalizationR.string.resource_form_password)) {
        Column {
            TextInput(
                title = stringResource(LocalizationR.string.resource_form_main_uri),
                text = mainUri,
                onTextChange = { onIntent(PasswordMainUriTextChanged(it)) },
                testTag = ResourceForm.URI_INPUT,
            )
            Spacer(modifier = Modifier.height(16.dp))
            TextInput(
                title = stringResource(LocalizationR.string.resource_form_username),
                text = username,
                onTextChange = { onIntent(PasswordUsernameTextChanged(it)) },
                testTag = ResourceForm.USERNAME_INPUT,
            )
            Spacer(modifier = Modifier.height(16.dp))
            PasswordGenerationInput(
                password = password,
                passwordStrength = passwordStrength,
                entropy = passwordEntropyBits,
                onPasswordChange = { onIntent(PasswordTextChanged(it)) },
                onGenerateClick = { onIntent(GeneratePassword) },
            )
            Spacer(modifier = Modifier.height(16.dp))
            SettingRow(
                leadingIconResId = CoreUiR.drawable.ic_cog,
                text = stringResource(LocalizationR.string.resource_form_advanced_password_generation),
                onClick = { onIntent(OpenAdvancedSecretGeneration) },
            )
        }
    }
}

@Composable
private fun TotpSection(
    totpSecret: String,
    totpSecretError: TotpSecretValidationError?,
    totpIssuer: String,
    onIntent: (ResourceFormIntent) -> Unit,
) {
    Section(title = stringResource(LocalizationR.string.resource_form_totp)) {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                TextInput(
                    title = stringResource(LocalizationR.string.resource_form_totp_secret),
                    hint = stringResource(LocalizationR.string.resource_form_totp_secret),
                    text = totpSecret,
                    onTextChange = { onIntent(TotpSecretChanged(it)) },
                    state =
                        if (totpSecretError == null) {
                            Default
                        } else {
                            Error(getTotpSecretErrorMessage(LocalContext.current, totpSecretError))
                        },
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                SecondaryIconButton(
                    modifier = Modifier.size(56.dp),
                    onClick = { onIntent(ScanTotp) },
                    icon = painterResource(CoreUiR.drawable.ic_camera),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            TextInput(
                title = stringResource(LocalizationR.string.resource_form_totp_url_issuer),
                hint = stringResource(LocalizationR.string.resource_form_totp_url),
                text = totpIssuer,
                onTextChange = { onIntent(TotpUrlChanged(it)) },
            )
            Spacer(modifier = Modifier.height(16.dp))
            SettingRow(
                leadingIconResId = CoreUiR.drawable.ic_cog,
                text = stringResource(LocalizationR.string.resource_form_totp_more_settings),
                onClick = { onIntent(GoToTotpMoreSettings) },
            )
        }
    }
}

@Composable
private fun PinCodeLeadingSection(
    pinCode: String,
    pinCodeError: PinCodeValidationError?,
    onIntent: (ResourceFormIntent) -> Unit,
) {
    Section(title = stringResource(LocalizationR.string.resource_form_pin_code)) {
        Column {
            Row(verticalAlignment = Alignment.Bottom) {
                PasswordInput(
                    title = stringResource(LocalizationR.string.resource_form_pin_code_code),
                    hint = stringResource(LocalizationR.string.resource_form_enter_pin_code),
                    text = pinCode,
                    onTextChange = { onIntent(PinCodeChanged(it)) },
                    state =
                        if (pinCodeError == null) {
                            Default
                        } else {
                            Error(getPinCodeErrorMessage(LocalContext.current, pinCodeError))
                        },
                    modifier = Modifier.weight(1f),
                )
                Spacer(modifier = Modifier.width(8.dp))
                SecondaryIconButton(
                    modifier = Modifier.size(56.dp),
                    onClick = { onIntent(GeneratePinCode) },
                    icon = painterResource(CoreUiR.drawable.ic_password_generate),
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            SettingRow(
                leadingIconResId = CoreUiR.drawable.ic_cog,
                text = stringResource(LocalizationR.string.resource_form_pin_code_advanced),
                onClick = { onIntent(GoToPinCodeAdvancedGeneration) },
            )
        }
    }
}

@Composable
private fun StandaloneNoteSection(
    note: String,
    noteError: NoteValidationError?,
    onIntent: (ResourceFormIntent) -> Unit,
) {
    Section(title = stringResource(LocalizationR.string.resource_form_note)) {
        TextInput(
            title = stringResource(LocalizationR.string.resource_form_note_content),
            hint = stringResource(LocalizationR.string.resource_form_enter_note),
            text = note,
            onTextChange = { onIntent(NoteChanged(it)) },
            minLines = 3,
            state =
                if (noteError == null) {
                    Default
                } else {
                    Error(getNoteErrorMessage(LocalContext.current, noteError))
                },
        )
    }
}

@Composable
private fun PasskeySection(
    relyingPartyId: String,
    username: String,
    website: String,
    displayName: String,
) {
    val isUsernameEmpty = username.isBlank()

    Section(title = stringResource(LocalizationR.string.resource_details_passkey_header)) {
        Column {
            ItemWithHeader(
                headerText = stringResource(LocalizationR.string.resource_details_passkey_relying_party),
                value = relyingPartyId,
            )
            ItemWithHeader(
                headerText = stringResource(LocalizationR.string.resource_form_username),
                value = if (isUsernameEmpty) stringResource(LocalizationR.string.no_username) else username,
                valueFontStyle = if (isUsernameEmpty) FontStyle.Italic else FontStyle.Normal,
                modifier = Modifier.padding(top = 16.dp),
            )
            if (website.isNotBlank()) {
                ItemWithHeader(
                    headerText = stringResource(LocalizationR.string.resource_form_main_uri),
                    value = website,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            if (displayName.isNotBlank()) {
                ItemWithHeader(
                    headerText = stringResource(LocalizationR.string.resource_form_passkey_display_name),
                    value = displayName,
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun LeadingContentPasswordPreview() {
    PassboltTheme {
        LeadingContent(
            leadingContentType = PASSWORD,
            passwordData =
                PasswordData(
                    mainUri = "https://passbolt.com",
                    username = "ada@passbolt.com",
                    password = "p@ssb0lt!",
                    passwordStrength = PasswordStrength.Strong,
                    passwordEntropyBits = 60.0,
                ),
            totpData = TotpData(),
            noteData = NoteData(),
            pinCodeData = PinCodeData(),
            passkeyData = PasskeyData(),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LeadingContentTotpPreview() {
    PassboltTheme {
        LeadingContent(
            leadingContentType = TOTP,
            passwordData = PasswordData(),
            totpData =
                TotpData(
                    totpSecret = "JBSWY3DPEHPK3PXP",
                    totpIssuer = "passbolt.com",
                ),
            noteData = NoteData(),
            pinCodeData = PinCodeData(),
            passkeyData = PasskeyData(),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LeadingContentNotePreview() {
    PassboltTheme {
        LeadingContent(
            leadingContentType = STANDALONE_NOTE,
            passwordData = PasswordData(),
            totpData = TotpData(),
            noteData =
                NoteData(
                    note = "This is a secret note",
                ),
            pinCodeData = PinCodeData(),
            passkeyData = PasskeyData(),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LeadingContentPinCodePreview() {
    PassboltTheme {
        LeadingContent(
            leadingContentType = PIN_CODE,
            passwordData = PasswordData(),
            totpData = TotpData(),
            noteData = NoteData(),
            pinCodeData = PinCodeData(pinCode = "1234"),
            passkeyData = PasskeyData(),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LeadingContentPinCodeErrorPreview() {
    PassboltTheme {
        LeadingContent(
            leadingContentType = PIN_CODE,
            passwordData = PasswordData(),
            totpData = TotpData(),
            noteData = NoteData(),
            pinCodeData =
                PinCodeData(
                    pinCode = "12",
                    pinCodeError = PinCodeValidationError.TooShort(minLength = 4),
                ),
            passkeyData = PasskeyData(),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun LeadingContentPasskeyPreview() {
    PassboltTheme {
        LeadingContent(
            leadingContentType = PASSKEY,
            passwordData = PasswordData(),
            totpData = TotpData(),
            noteData = NoteData(),
            pinCodeData = PinCodeData(),
            passkeyData =
                PasskeyData(
                    relyingPartyId = "passbolt.com",
                    username = "ada@passbolt.com",
                    website = "https://passbolt.com",
                    displayName = "Ada Lovelace",
                ),
            onIntent = {},
        )
    }
}
