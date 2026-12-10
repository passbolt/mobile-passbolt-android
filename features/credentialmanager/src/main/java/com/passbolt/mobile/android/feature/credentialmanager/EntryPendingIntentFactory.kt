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

package com.passbolt.mobile.android.feature.credentialmanager

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.net.Uri
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerActivity
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerActivity.Companion.EXTRA_REQUEST_KIND_NAME
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerActivity.Companion.EXTRA_RESOURCE_ID

internal class EntryPendingIntentFactory(
    private val context: Context,
) {
    fun pendingIntent(
        kind: CredentialManagerRequestKind,
        resourceId: String?,
        entryPath: String,
        requestCode: Int,
    ): PendingIntent =
        PendingIntent.getActivity(
            context,
            requestCode,
            activityIntent(kind, resourceId, entryPath),
            PendingIntent.FLAG_MUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
        )

    private fun activityIntent(
        kind: CredentialManagerRequestKind,
        resourceId: String?,
        entryPath: String,
    ): Intent =
        Intent(context, CredentialManagerActivity::class.java).apply {
            data = entryUri(entryPath)
            putExtra(EXTRA_REQUEST_KIND_NAME, kind.name)
            resourceId?.let { putExtra(EXTRA_RESOURCE_ID, it) }
        }

    private fun entryUri(entryPath: String): Uri =
        Uri
            .Builder()
            .scheme(ENTRY_URI_SCHEME)
            .authority(ENTRY_URI_AUTHORITY)
            .appendPath(entryPath)
            .build()

    private companion object {
        private const val ENTRY_URI_SCHEME = "passbolt"
        private const val ENTRY_URI_AUTHORITY = "credential"
    }
}
