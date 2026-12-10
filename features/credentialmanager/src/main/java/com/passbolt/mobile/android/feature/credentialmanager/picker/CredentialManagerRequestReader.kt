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

package com.passbolt.mobile.android.feature.credentialmanager.picker

import android.content.Intent
import androidx.credentials.provider.PendingIntentHandler
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerActivity.Companion.EXTRA_REQUEST_KIND_NAME
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerActivity.Companion.EXTRA_RESOURCE_ID
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasskeyCreation
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasskeyEntry
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasswordCreation
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasswordEntry
import timber.log.Timber

internal class CredentialManagerRequestReader {
    fun read(intent: Intent?): CredentialManagerRequest? {
        if (intent == null) {
            Timber.w("[CredMan] No intent to read the request from")
            return null
        }
        val kind = requestKind(intent) ?: return null
        val request =
            when (kind) {
                PASSKEY_CREATION -> passkeyCreation(intent)
                PASSKEY_ENTRY -> passkeyEntry(intent)
                PASSWORD_CREATION -> passwordCreation(intent)
                PASSWORD_ENTRY -> passwordEntry(intent)
            }
        Timber.d("[CredMan] Request of kind %s read from the intent: %b", kind, request != null)
        return request
    }

    private fun requestKind(intent: Intent): CredentialManagerRequestKind? {
        val kindName = intent.getStringExtra(EXTRA_REQUEST_KIND_NAME)
        val kind = CredentialManagerRequestKind.entries.firstOrNull { it.name == kindName }
        if (kind == null) {
            Timber.w("[CredMan] The intent carries no known request kind")
        }
        return kind
    }

    private fun passkeyCreation(intent: Intent): PasskeyCreation? =
        PendingIntentHandler.retrieveProviderCreateCredentialRequest(intent)?.let(::PasskeyCreation)

    private fun passkeyEntry(intent: Intent): PasskeyEntry? {
        val resourceId = intent.getStringExtra(EXTRA_RESOURCE_ID)
        if (resourceId.isNullOrBlank()) {
            Timber.w("[CredMan] The passkey entry intent carries no resource id")
            return null
        }
        return PendingIntentHandler.retrieveProviderGetCredentialRequest(intent)?.let { PasskeyEntry(it, resourceId) }
    }

    private fun passwordCreation(intent: Intent): PasswordCreation? =
        PendingIntentHandler.retrieveProviderCreateCredentialRequest(intent)?.let(::PasswordCreation)

    private fun passwordEntry(intent: Intent): PasswordEntry? {
        val resourceId = intent.getStringExtra(EXTRA_RESOURCE_ID)
        if (resourceId.isNullOrBlank()) {
            Timber.w("[CredMan] The password entry intent carries no resource id")
            return null
        }
        return PendingIntentHandler.retrieveProviderGetCredentialRequest(intent)?.let { PasswordEntry(it, resourceId) }
    }
}
