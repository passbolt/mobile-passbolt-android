/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2026 Passbolt SA
 *
 * This program is free software: you can redistribute it and/or modify it under the terms of the GNU Affero General
 * Public License (AGPL) as published by the Free Software Foundation version 3.
 *
 * The name "Passbolt" is a registered trademark of Passbolt SA, and Passbolt SA hereby declines to grant a trademark
 * license to "Passbolt" pursuant to the GNU Affero General Public License version 3 Section 7(e), without a separate
 * agreement with Passbolt SA.
 *
 * This program is distributed in the hope that it will be useful, but WITHOUT ANY WARRANTY; without even the implied
 * warranty of MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE. See GNU Affero General Public License for more details.
 *
 * You should have received a copy of the GNU Affero General Public License along with this program. If not,
 * see GNU Affero General Public License v3 (http://www.gnu.org/licenses/agpl-3.0.html).
 *
 * @copyright Copyright (c) Passbolt SA (https://www.passbolt.com)
 * @license https://opensource.org/licenses/AGPL-3.0 AGPL License
 * @link https://www.passbolt.com Passbolt (tm)
 * @since v1.0
 */

package com.passbolt.mobile.android.feature.main.mainscreen.encouragements.credentialprovider

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringArrayResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.AnnotatedString
import androidx.compose.ui.text.fromHtml
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.passbolt.mobile.android.core.compose.PassboltTheme
import com.passbolt.mobile.android.core.ui.button.PrimaryButton
import com.passbolt.mobile.android.core.ui.circlestepsview.CircleStepIcon
import com.passbolt.mobile.android.core.ui.circlestepsview.CircleStepItemModel
import com.passbolt.mobile.android.core.ui.circlestepsview.CircleStepsView
import com.passbolt.mobile.android.core.localization.R as LocalizationR
import com.passbolt.mobile.android.core.ui.R as CoreUiR

@Composable
fun EncourageCredentialProviderDialog(
    isCredentialProviderPickerUsed: Boolean,
    onGoToSettings: () -> Unit,
    onClose: () -> Unit,
) {
    Dialog(
        onDismissRequest = onClose,
        properties =
            DialogProperties(
                dismissOnBackPress = true,
                dismissOnClickOutside = false,
                usePlatformDefaultWidth = false,
            ),
    ) {
        EncourageCredentialProviderContent(
            isCredentialProviderPickerUsed = isCredentialProviderPickerUsed,
            onGoToSettings = onGoToSettings,
            onClose = onClose,
        )
    }
}

@Composable
fun EncourageCredentialProviderContent(
    isCredentialProviderPickerUsed: Boolean,
    onGoToSettings: () -> Unit,
    onClose: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val stepsResId =
        if (isCredentialProviderPickerUsed) {
            LocalizationR.array.dialog_encourage_credential_provider_picker_setup_steps
        } else {
            LocalizationR.array.dialog_encourage_credential_provider_settings_setup_steps
        }
    val steps =
        stringArrayResource(stepsResId)
            .mapIndexed { index, text ->
                CircleStepItemModel(
                    text = AnnotatedString.fromHtml(text),
                    icon = CREDENTIAL_PROVIDER_SETUP_STEPS_ICONS.getOrNull(index),
                )
            }

    Surface(
        modifier = modifier.fillMaxSize(),
        color = MaterialTheme.colorScheme.background,
    ) {
        Column(
            modifier =
                Modifier
                    .fillMaxSize()
                    .verticalScroll(rememberScrollState())
                    .padding(horizontal = 16.dp),
        ) {
            IconButton(
                onClick = onClose,
                modifier =
                    Modifier
                        .align(Alignment.End)
                        .padding(top = 16.dp),
            ) {
                Image(
                    painter = painterResource(CoreUiR.drawable.ic_close),
                    contentDescription = null,
                )
            }

            Spacer(modifier = Modifier.weight(1f))

            Text(
                text = stringResource(LocalizationR.string.dialog_encourage_credential_provider_title),
                style = MaterialTheme.typography.headlineSmall,
                color = MaterialTheme.colorScheme.onBackground,
                modifier = Modifier.fillMaxWidth(),
                textAlign = TextAlign.Center,
            )

            if (isCredentialProviderPickerUsed) {
                Text(
                    text = stringResource(LocalizationR.string.dialog_encourage_credential_provider_autofill_notice),
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .padding(top = 16.dp),
                    textAlign = TextAlign.Center,
                )
            }

            Spacer(modifier = Modifier.height(48.dp))

            CircleStepsView(
                steps = steps,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp),
            )

            Spacer(modifier = Modifier.weight(1f))

            PrimaryButton(
                text = stringResource(LocalizationR.string.dialog_encourage_autofill_go_to_settings),
                onClick = onGoToSettings,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .padding(bottom = 24.dp),
            )

            TextButton(
                onClick = onClose,
                modifier =
                    Modifier
                        .align(Alignment.CenterHorizontally)
                        .padding(bottom = 32.dp),
            ) {
                Text(
                    text = stringResource(LocalizationR.string.common_maybe_later),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }
    }
}

private val CREDENTIAL_PROVIDER_SETUP_STEPS_ICONS: List<CircleStepIcon> =
    listOf(
        CircleStepIcon.Drawable(CoreUiR.drawable.autofill_with_bg),
        CircleStepIcon.Drawable(CoreUiR.drawable.passbolt_with_bg),
    )

@Preview(showBackground = true)
@Composable
private fun EncourageCredentialProviderContentPreview() {
    PassboltTheme {
        EncourageCredentialProviderContent(
            isCredentialProviderPickerUsed = true,
            onGoToSettings = {},
            onClose = {},
        )
    }
}
