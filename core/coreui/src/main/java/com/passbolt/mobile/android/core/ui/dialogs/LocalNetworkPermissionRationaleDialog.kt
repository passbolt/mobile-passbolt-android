package com.passbolt.mobile.android.core.ui.dialogs

import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.window.DialogProperties
import com.passbolt.mobile.android.core.localization.R as LocalizationR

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

@Composable
fun LocalNetworkPermissionRationaleDialog(
    isVisible: Boolean,
    domain: String,
    onContinue: () -> Unit,
    onNotNow: () -> Unit,
) {
    if (isVisible) {
        AlertDialog(
            onDismissRequest = {},
            title = { Text(stringResource(LocalizationR.string.local_network_permission_dialog_title)) },
            text = { Text(stringResource(LocalizationR.string.local_network_permission_dialog_message, domain)) },
            confirmButton = {
                TextButton(onClick = onContinue) {
                    Text(stringResource(LocalizationR.string.local_network_permission_dialog_continue))
                }
            },
            dismissButton = {
                TextButton(onClick = onNotNow) {
                    Text(stringResource(LocalizationR.string.local_network_permission_dialog_not_now))
                }
            },
            properties =
                DialogProperties(
                    dismissOnBackPress = false,
                    dismissOnClickOutside = false,
                ),
        )
    }
}
