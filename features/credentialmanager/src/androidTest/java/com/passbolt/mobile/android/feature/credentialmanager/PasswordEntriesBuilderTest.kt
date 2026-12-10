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
import androidx.credentials.provider.BeginGetPasswordOption
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
import androidx.credentials.provider.BiometricPromptData
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.supportedresourceTypes.ContentType
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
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
class PasswordEntriesBuilderTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val entryPendingIntentFactory = EntryPendingIntentFactory(context)
    private val builder = PasswordEntriesBuilder(context, entryPendingIntentFactory)
    private val passkeyEntriesBuilder = PasskeyEntriesBuilder(context, entryPendingIntentFactory)
    private val option = BeginGetPasswordOption(emptySet(), Bundle(), "option-id")
    private val passkeyOption = BeginGetPublicKeyCredentialOption(Bundle(), "passkey-option-id", REQUEST_JSON)

    @Test
    fun aPasswordEntryShowsTheUserNameAndTheResourceNameAsItsDisplayName() {
        val candidate = candidate(RESOURCE_A, userName = "alice")

        val entry = builder.credentialEntry(entry(candidate), option, biometricPromptData = null)

        assertThat(entry.username.toString()).isEqualTo("alice")
        assertThat(entry.displayName?.toString()).isEqualTo(RESOURCE_NAME)
        assertThat(entry.beginGetCredentialOption).isSameInstanceAs(option)
    }

    @Test
    fun aPasswordEntryWithAnEmptyOrBlankUserNameShowsTheResourceNameWithoutADisplayName() {
        val empty = builder.credentialEntry(entry(candidate(RESOURCE_A, userName = "")), option, biometricPromptData = null)
        val blank = builder.credentialEntry(entry(candidate(RESOURCE_B, userName = " ")), option, biometricPromptData = null)

        assertThat(empty.username.toString()).isEqualTo(RESOURCE_NAME)
        assertThat(blank.username.toString()).isEqualTo(RESOURCE_NAME)
        assertThat(empty.displayName).isNull()
        assertThat(blank.displayName).isNull()
    }

    @Test
    fun aPasswordEntryWithAUserNameAndABlankResourceNameHasNoDisplayName() {
        val candidate = candidate(RESOURCE_A, userName = "alice", name = " ")

        val entry = builder.credentialEntry(entry(candidate), option, biometricPromptData = null)

        assertThat(entry.username.toString()).isEqualTo("alice")
        assertThat(entry.displayName).isNull()
    }

    @Test
    fun aPasswordEntryIsNeverAutoSelected() {
        val entry = builder.credentialEntry(entry(candidate(RESOURCE_A)), option, biometricPromptData = null)

        assertThat(entry.isAutoSelectAllowed).isFalse()
    }

    @Test
    fun aPasswordEntryIsLastUsedWhenItsResourceWasLastModified() {
        val modified = ZonedDateTime.parse("2026-10-30T10:15:30Z")
        val candidate = candidate(RESOURCE_A, modified = modified)

        val entry = builder.credentialEntry(entry(candidate), option, biometricPromptData = null)

        assertThat(entry.lastUsedTime).isEqualTo(modified.toInstant())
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
    fun theSystemBiometricPromptDataIsCarriedByPasswordEntriesAndTheCreateEntry() {
        val promptData = systemBiometricPromptData()

        assertThat(builder.credentialEntry(entry(candidate(RESOURCE_A)), option, promptData).biometricPromptData)
            .isSameInstanceAs(promptData)
        assertThat(builder.createEntry(ACCOUNT_EMAIL, promptData).biometricPromptData).isSameInstanceAs(promptData)
    }

    @Test
    fun entriesBuiltWithoutSystemBiometricPromptDataCarryNone() {
        assertThat(builder.credentialEntry(entry(candidate(RESOURCE_A)), option, biometricPromptData = null).biometricPromptData)
            .isNull()
        assertThat(builder.createEntry(ACCOUNT_EMAIL, biometricPromptData = null).biometricPromptData).isNull()
    }

    @Test
    fun aPasswordEntryAPasskeyEntryAndTheTwoCreateEntriesNeverShareAPendingIntent() {
        val password = builder.credentialEntry(entry(candidate(RESOURCE_A)), option, biometricPromptData = null)
        val otherPassword = builder.credentialEntry(entry(candidate(RESOURCE_B)), option, biometricPromptData = null)
        val passkey = passkeyEntriesBuilder.credentialEntry(passkeyEntry(RESOURCE_C), passkeyOption, biometricPromptData = null)
        val passwordCreation = builder.createEntry(ACCOUNT_EMAIL, biometricPromptData = null)
        val passkeyCreation = passkeyEntriesBuilder.createEntry(ACCOUNT_EMAIL, biometricPromptData = null)

        assertThat(
            listOf(
                password.pendingIntent,
                otherPassword.pendingIntent,
                passkey.pendingIntent,
                passwordCreation.pendingIntent,
                passkeyCreation.pendingIntent,
            ),
        ).containsNoDuplicates()
    }

    @Test
    fun theSameResourceGivesTheSamePendingIntent() {
        val first = builder.credentialEntry(entry(candidate(RESOURCE_A)), option, biometricPromptData = null)
        val second = builder.credentialEntry(entry(candidate(RESOURCE_A)), option, biometricPromptData = null)

        assertThat(second.pendingIntent).isEqualTo(first.pendingIntent)
    }

    private fun systemBiometricPromptData() =
        BiometricPromptData
            .Builder()
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setCryptoObject(BiometricPrompt.CryptoObject(Cipher.getInstance("AES/CBC/PKCS7Padding")))
            .build()

    private fun entry(candidate: PasswordCandidate) = PasswordEntry(option.id, candidate)

    private fun candidate(
        resourceId: String,
        userName: String = "alice",
        name: String = RESOURCE_NAME,
        modified: ZonedDateTime = ZonedDateTime.now(),
    ) = PasswordCandidate(
        resource = resource(resourceId, V5Default, modified),
        name = name,
        userName = userName,
        uris = listOf("https://example.com"),
    )

    private fun passkeyEntry(resourceId: String) =
        PasskeyEntry(
            optionId = passkeyOption.id,
            candidate =
                PasskeyCandidate(
                    resource = resource(resourceId, V5Passkey, ZonedDateTime.now()),
                    name = "Example",
                    rpId = "example.com",
                    credentialId = "Y3JlZGVudGlhbC1pZA",
                    userName = "alice",
                    userHandle = "dXNlci1oYW5kbGU",
                ),
            isAutoSelectAllowed = false,
        )

    private fun resource(
        resourceId: String,
        contentType: ContentType,
        modified: ZonedDateTime,
    ) = ResourceUiModel(
        resourceId = resourceId,
        resourceTypeId = "resource-type-id",
        slug = contentType.slug,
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
        private const val RESOURCE_NAME = "Example"
        private const val REQUEST_JSON = """{"challenge":"AAECAw","rpId":"example.com"}"""
        private const val RESOURCE_A = "0f3a5b2c-1d4e-4f60-8a7b-9c0d1e2f3a4b"
        private const val RESOURCE_B = "6b7c8d9e-0f1a-4b2c-9d3e-4f5a6b7c8d9e"
        private const val RESOURCE_C = "2c4e6a80-3b5d-4f71-9a8c-0d1e2f3a4b5c"
        private const val ACCOUNT_EMAIL = "ada@passbolt.com"
    }
}
