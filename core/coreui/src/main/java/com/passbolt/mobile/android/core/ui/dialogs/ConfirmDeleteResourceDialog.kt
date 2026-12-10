/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2021 Passbolt SA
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
package com.passbolt.mobile.android.core.ui.dialogs

import android.content.Context
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import com.passbolt.mobile.android.ui.ResourceUiModel
import com.passbolt.mobile.android.ui.isPasskey
import com.passbolt.mobile.android.core.localization.R as LocalizationR

@Composable
fun ConfirmResourceDeleteAlertDialog(
    isVisible: Boolean,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
    message: String = stringResource(LocalizationR.string.resource_will_be_deleted),
) {
    if (isVisible) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(LocalizationR.string.are_you_sure)) },
            text = { Text(message) },
            confirmButton = {
                TextButton(onClick = onConfirm) {
                    Text(stringResource(LocalizationR.string.delete))
                }
            },
            dismissButton = {
                TextButton(onClick = onDismiss) {
                    Text(stringResource(LocalizationR.string.cancel))
                }
            },
        )
    }
}

fun getResourceDeleteConfirmationMessage(
    context: Context,
    resource: ResourceUiModel?,
): String =
    if (resource?.isPasskey() == true) {
        context.getString(
            LocalizationR.string.passkey_will_be_deleted,
            resource.metadataJsonModel.passkey
                ?.rpId
                .orEmpty(),
        )
    } else {
        context.getString(LocalizationR.string.resource_will_be_deleted)
    }
