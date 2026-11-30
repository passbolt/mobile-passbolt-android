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

package com.passbolt.mobile.android.feature.resourcedetails.details.ui

import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import com.passbolt.mobile.android.core.compose.PassboltTheme
import com.passbolt.mobile.android.core.localization.R
import com.passbolt.mobile.android.core.ui.header.ActionIcon
import com.passbolt.mobile.android.core.ui.header.ItemWithHeader
import com.passbolt.mobile.android.core.ui.header.ValueStyle
import com.passbolt.mobile.android.core.ui.section.Section
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsIntent
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsIntent.CopyUrl
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsIntent.CopyUsername
import java.time.ZonedDateTime

@Composable
internal fun PasskeySection(
    relyingPartyId: String,
    username: String,
    mainUri: String,
    supportsPrf: Boolean,
    modified: ZonedDateTime,
    onIntent: (ResourceDetailsIntent) -> Unit,
    modifier: Modifier = Modifier,
) {
    val isUsernameEmpty = username.isBlank()

    Section(title = stringResource(R.string.resource_details_passkey_header), modifier = modifier) {
        Column {
            ItemWithHeader(
                headerText = stringResource(R.string.resource_details_passkey_relying_party),
                value = relyingPartyId,
                isTextSelectable = true,
            )
            ItemWithHeader(
                headerText = stringResource(R.string.resource_details_username_header),
                value = if (isUsernameEmpty) stringResource(R.string.no_username) else username,
                actionIcon = if (isUsernameEmpty) ActionIcon.NONE else ActionIcon.COPY,
                valueFontStyle = if (isUsernameEmpty) FontStyle.Italic else FontStyle.Normal,
                onItemClick = { if (!isUsernameEmpty) onIntent(CopyUsername) },
                onActionClick = { if (!isUsernameEmpty) onIntent(CopyUsername) },
                modifier = Modifier.padding(top = 16.dp),
            )
            if (mainUri.isNotBlank()) {
                ItemWithHeader(
                    headerText = stringResource(R.string.resource_details_url_header),
                    value = mainUri,
                    valueStyle = ValueStyle.Linkified,
                    actionIcon = ActionIcon.COPY,
                    onItemClick = { onIntent(CopyUrl) },
                    onActionClick = { onIntent(CopyUrl) },
                    modifier = Modifier.padding(top = 16.dp),
                )
            }
            ItemWithHeader(
                headerText = stringResource(R.string.resource_details_passkey_prf),
                value =
                    stringResource(
                        if (supportsPrf) {
                            R.string.resource_details_passkey_prf_supported
                        } else {
                            R.string.resource_details_passkey_prf_not_supported
                        },
                    ),
                modifier = Modifier.padding(top = 16.dp),
            )
            ItemWithHeader(
                headerText = stringResource(R.string.resource_details_passkey_modified),
                value = modified.toRelativeTimeText(),
                modifier = Modifier.padding(top = 16.dp),
            )
        }
    }
}

@Preview(showBackground = true)
@Composable
private fun PasskeySectionPreview() {
    PassboltTheme {
        PasskeySection(
            relyingPartyId = "passbolt.local",
            username = "john@passbolt.com",
            mainUri = "https://passbolt.local",
            supportsPrf = true,
            modified = ZonedDateTime.now().minusDays(2),
            onIntent = {},
        )
    }
}

@Preview(showBackground = true)
@Composable
private fun PasskeySectionNoUsernamePreview() {
    PassboltTheme {
        PasskeySection(
            relyingPartyId = "passbolt.local",
            username = "",
            mainUri = "",
            supportsPrf = false,
            modified = ZonedDateTime.now().minusDays(2),
            onIntent = {},
        )
    }
}
