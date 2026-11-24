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
import android.net.Uri
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerActivity.Companion.EXTRA_REQUEST_KIND_NAME
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerActivity.Companion.EXTRA_RESOURCE_ID
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class CredentialManagerRequestReaderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val reader = CredentialManagerRequestReader()

    @Test
    fun noIntentIsNotARequest() {
        assertThat(reader.read(null)).isNull()
    }

    @Test
    fun anIntentWithoutARequestKindIsNotARequest() {
        assertThat(reader.read(Intent())).isNull()
    }

    @Test
    fun anUnknownRequestKindIsNotARequest() {
        val intent = credentialManagerIntent(UNKNOWN_KIND, RESOURCE_ID, ENTRY_URI)

        assertThat(reader.read(intent)).isNull()
    }

    @Test
    fun aPasskeyEntryWithoutAResourceIdIsNotARequest() {
        val intent = credentialManagerIntent(PASSKEY_ENTRY.name, resourceId = null, entryUri = ENTRY_URI)

        assertThat(reader.read(intent)).isNull()
    }

    @Test
    fun aPasskeyEntryWithABlankResourceIdIsNotARequest() {
        val intent = credentialManagerIntent(PASSKEY_ENTRY.name, resourceId = " ", entryUri = ENTRY_URI)

        assertThat(reader.read(intent)).isNull()
    }

    @Test
    fun aPasskeyEntryWithoutTheAndroidRequestIsNotARequest() {
        val intent = credentialManagerIntent(PASSKEY_ENTRY.name, RESOURCE_ID, ENTRY_URI)

        assertThat(reader.read(intent)).isNull()
    }

    @Test
    fun aPasskeyCreationWithoutTheAndroidRequestIsNotARequest() {
        val intent = credentialManagerIntent(PASSKEY_CREATION.name, resourceId = null, entryUri = CREATE_URI)

        assertThat(reader.read(intent)).isNull()
    }

    @Test
    fun aPasswordEntryWithoutAResourceIdIsNotARequest() {
        val intent = credentialManagerIntent(PASSWORD_ENTRY.name, resourceId = null, entryUri = ENTRY_URI)

        assertThat(reader.read(intent)).isNull()
    }

    @Test
    fun aPasswordEntryWithABlankResourceIdIsNotARequest() {
        val intent = credentialManagerIntent(PASSWORD_ENTRY.name, resourceId = " ", entryUri = ENTRY_URI)

        assertThat(reader.read(intent)).isNull()
    }

    @Test
    fun aPasswordEntryWithoutTheAndroidRequestIsNotARequest() {
        val intent = credentialManagerIntent(PASSWORD_ENTRY.name, RESOURCE_ID, ENTRY_URI)

        assertThat(reader.read(intent)).isNull()
    }

    @Test
    fun aPasswordCreationWithoutTheAndroidRequestIsNotARequest() {
        val intent = credentialManagerIntent(PASSWORD_CREATION.name, resourceId = null, entryUri = CREATE_PASSWORD_URI)

        assertThat(reader.read(intent)).isNull()
    }

    private fun credentialManagerIntent(
        requestKindName: String,
        resourceId: String?,
        entryUri: Uri,
    ) = Intent(context, CredentialManagerActivity::class.java).apply {
        data = entryUri
        putExtra(EXTRA_REQUEST_KIND_NAME, requestKindName)
        resourceId?.let { putExtra(EXTRA_RESOURCE_ID, it) }
    }

    private companion object {
        private const val UNKNOWN_KIND = "UNLOCK"
        private const val RESOURCE_ID = "0f3a5b2c-1d4e-4f60-8a7b-9c0d1e2f3a4b"
        private val ENTRY_URI = Uri.parse("passbolt://credential/$RESOURCE_ID")
        private val CREATE_URI = Uri.parse("passbolt://credential/create")
        private val CREATE_PASSWORD_URI = Uri.parse("passbolt://credential/create-password")
    }
}
