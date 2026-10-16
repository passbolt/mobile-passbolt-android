package com.passbolt.mobile.android.core.ui.dialogs

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.height
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.passbolt.mobile.android.core.localization.R as LocalizationR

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

@Composable
fun ServerNotReachableDialog(
    isVisible: Boolean,
    domain: String,
    onDismiss: () -> Unit,
    canGrantLocalNetworkPermission: Boolean = false,
    onGrantLocalNetworkPermission: () -> Unit = {},
) {
    if (isVisible) {
        AlertDialog(
            onDismissRequest = onDismiss,
            title = { Text(stringResource(LocalizationR.string.dialog_server_not_reachable_title)) },
            text = {
                Column {
                    Text(stringResource(LocalizationR.string.dialog_server_not_reachable_message, domain))
                    if (canGrantLocalNetworkPermission) {
                        Spacer(modifier = Modifier.height(8.dp))
                        Text(stringResource(LocalizationR.string.dialog_server_not_reachable_local_network_hint))
                    }
                }
            },
            confirmButton = {
                if (canGrantLocalNetworkPermission) {
                    TextButton(onClick = onGrantLocalNetworkPermission) {
                        Text(stringResource(LocalizationR.string.dialog_server_not_reachable_grant_permission))
                    }
                } else {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(LocalizationR.string.dialog_server_not_reachable_got_it))
                    }
                }
            },
            dismissButton = {
                if (canGrantLocalNetworkPermission) {
                    TextButton(onClick = onDismiss) {
                        Text(stringResource(LocalizationR.string.dialog_server_not_reachable_got_it))
                    }
                }
            },
        )
    }
}
