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

import android.os.Build
import android.os.Bundle
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import androidx.biometric.BiometricPrompt
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
import androidx.credentials.provider.BiometricPromptData
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import org.junit.Test
import org.junit.runner.RunWith
import java.time.ZonedDateTime
import javax.crypto.Cipher
import com.passbolt.mobile.android.core.localization.R as LocalizationR

@RunWith(AndroidJUnit4::class)
class PasskeyEntriesBuilderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val builder = PasskeyEntriesBuilder(context, EntryPendingIntentFactory(context))
    private val option = BeginGetPublicKeyCredentialOption(Bundle(), "option-id", REQUEST_JSON)

    @Test
    fun passkeyEntriesAndTheCreateEntryNeverShareAPendingIntent() {
        val first = builder.credentialEntry(entry(candidate(RESOURCE_A)), option, biometricPromptData = null)
        val second = builder.credentialEntry(entry(candidate(RESOURCE_B)), option, biometricPromptData = null)
        val create = builder.createEntry(ACCOUNT_EMAIL, biometricPromptData = null)

        assertThat(first.pendingIntent).isNotEqualTo(second.pendingIntent)
        assertThat(first.pendingIntent).isNotEqualTo(create.pendingIntent)
        assertThat(second.pendingIntent).isNotEqualTo(create.pendingIntent)
        assertThat(builder.credentialEntry(entry(candidate(RESOURCE_A)), option, biometricPromptData = null).pendingIntent)
            .isEqualTo(first.pendingIntent)
    }

    @Test
    fun aPasskeyEntryShowsTheUserNameAndTheResourceNameAsItsDisplayNameAndCarriesTheAutoSelectDecision() {
        val candidate = candidate(RESOURCE_A, userName = "alice")

        val entry = builder.credentialEntry(entry(candidate, isAutoSelectAllowed = true), option, biometricPromptData = null)

        assertThat(entry.username.toString()).isEqualTo("alice")
        assertThat(entry.displayName?.toString()).isEqualTo(RESOURCE_NAME)
        assertThat(entry.isAutoSelectAllowed).isTrue()
        assertThat(entry.beginGetCredentialOption).isSameInstanceAs(option)
    }

    @Test
    fun aPasskeyEntryWithAnEmptyOrBlankUserNameShowsTheResourceNameWithoutADisplayName() {
        val empty = builder.credentialEntry(entry(candidate(RESOURCE_A)), option, biometricPromptData = null)
        val blank = builder.credentialEntry(entry(candidate(RESOURCE_B, userName = " ")), option, biometricPromptData = null)

        assertThat(empty.username.toString()).isEqualTo(RESOURCE_NAME)
        assertThat(blank.username.toString()).isEqualTo(RESOURCE_NAME)
        assertThat(empty.displayName).isNull()
        assertThat(blank.displayName).isNull()
        assertThat(empty.isAutoSelectAllowed).isFalse()
    }

    @Test
    fun aPasskeyEntryWithAUserNameAndABlankResourceNameHasNoDisplayName() {
        val candidate = candidate(RESOURCE_A, userName = "alice", name = " ")

        val entry = builder.credentialEntry(entry(candidate), option, biometricPromptData = null)

        assertThat(entry.username.toString()).isEqualTo("alice")
        assertThat(entry.displayName).isNull()
    }

    @Test
    fun aPasskeyEntryWithoutAUserNameAndAResourceNameShowsTheRelyingPartyId() {
        val empty = builder.credentialEntry(entry(candidate(RESOURCE_A, name = "")), option, biometricPromptData = null)
        val blank = builder.credentialEntry(entry(candidate(RESOURCE_B, userName = " ", name = " ")), option, biometricPromptData = null)

        assertThat(empty.username.toString()).isEqualTo(RP_ID)
        assertThat(blank.username.toString()).isEqualTo(RP_ID)
        assertThat(empty.displayName).isNull()
        assertThat(blank.displayName).isNull()
    }

    @Test
    fun theCreateEntryIsLabelledWithTheAccountEmail() {
        val create = builder.createEntry(ACCOUNT_EMAIL, biometricPromptData = null)

        assertThat(create.accountName.toString()).isEqualTo(ACCOUNT_EMAIL)
        assertThat(create.description?.toString())
            .isEqualTo(context.getString(LocalizationR.string.credential_manager_save_in_passbolt))
    }

    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.VANILLA_ICE_CREAM)
    fun theSystemBiometricPromptDataIsCarriedByPasskeyEntriesAndTheCreateEntry() {
        val promptData = systemBiometricPromptData()

        assertThat(builder.credentialEntry(entry(candidate(RESOURCE_A)), option, promptData).biometricPromptData)
            .isSameInstanceAs(promptData)
        assertThat(builder.createEntry(ACCOUNT_EMAIL, promptData).biometricPromptData).isSameInstanceAs(promptData)
    }

    @Test
    @SdkSuppress(minSdkVersion = Build.VERSION_CODES.VANILLA_ICE_CREAM)
    fun aPasskeyEntryWithTheSystemBiometricPromptIsNeverAutoSelected() {
        val entry =
            builder.credentialEntry(entry(candidate(RESOURCE_A), isAutoSelectAllowed = true), option, systemBiometricPromptData())

        assertThat(entry.isAutoSelectAllowed).isFalse()
        assertThat(entry.biometricPromptData).isNotNull()
    }

    @Test
    fun entriesBuiltWithoutSystemBiometricPromptDataCarryNone() {
        assertThat(builder.credentialEntry(entry(candidate(RESOURCE_A)), option, biometricPromptData = null).biometricPromptData)
            .isNull()
        assertThat(builder.createEntry(ACCOUNT_EMAIL, biometricPromptData = null).biometricPromptData).isNull()
    }

    @Test
    fun aPasskeyEntryIsLastUsedWhenItsResourceWasLastModified() {
        val modified = ZonedDateTime.parse("2026-10-30T10:15:30Z")
        val candidate = candidate(RESOURCE_A, modified = modified)

        val entry = builder.credentialEntry(entry(candidate), option, biometricPromptData = null)

        assertThat(entry.lastUsedTime).isEqualTo(modified.toInstant())
    }

    private fun systemBiometricPromptData() =
        BiometricPromptData
            .Builder()
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setCryptoObject(BiometricPrompt.CryptoObject(Cipher.getInstance("AES/CBC/PKCS7Padding")))
            .build()

    private fun entry(
        candidate: PasskeyCandidate,
        isAutoSelectAllowed: Boolean = false,
    ) = PasskeyEntry(option.id, candidate, isAutoSelectAllowed)

    private fun candidate(
        resourceId: String,
        userName: String = "",
        name: String = RESOURCE_NAME,
        modified: ZonedDateTime = ZonedDateTime.now(),
    ) = PasskeyCandidate(
        resource = resource(resourceId, modified),
        name = name,
        rpId = RP_ID,
        credentialId = CREDENTIAL_ID,
        userName = userName,
        userHandle = "dXNlci1oYW5kbGU",
    )

    private fun resource(
        resourceId: String,
        modified: ZonedDateTime,
    ) = ResourceUiModel(
        resourceId = resourceId,
        resourceTypeId = "resource-type-id",
        slug = V5Passkey.slug,
        folderId = null,
        permission = ResourcePermission.READ,
        favouriteId = null,
        modified = modified,
        expiry = null,
        metadataKeyId = null,
        metadataKeyType = null,
        metadataJsonModel = MetadataJsonModel("{}"),
    )

    private companion object {
        private const val RP_ID = "example.com"
        private const val RESOURCE_NAME = "Example account"
        private const val REQUEST_JSON = """{"challenge":"AAECAw","rpId":"example.com"}"""
        private const val RESOURCE_A = "0f3a5b2c-1d4e-4f60-8a7b-9c0d1e2f3a4b"
        private const val RESOURCE_B = "6b7c8d9e-0f1a-4b2c-9d3e-4f5a6b7c8d9e"
        private const val ACCOUNT_EMAIL = "ada@passbolt.com"
        private const val CREDENTIAL_ID = "Y3JlZGVudGlhbC1pZA"
    }
}
