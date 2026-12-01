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

import com.google.common.truth.Truth.assertThat
import com.google.gson.JsonParser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.CannotCreateWithCurrentConfig
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.CryptoFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Failure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.FetchFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.JsonSchemaValidationFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyDeleted
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyModified
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyVerificationFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.PermissionsDrifted
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.ShareFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.SimulateShareFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Success
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Unauthorized
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionsInteractor
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase.Output.CreationContentType
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase.Output.NotPossibleNotCreateResource
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveDeletedMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveMetadataKeyToTrust
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveRefused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveTypeNoLongerOffered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.Saved
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.serializers.jsonschema.SchemaEntity
import com.passbolt.mobile.android.supportedresourceTypes.ContentType
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordAndDescription
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.ui.LeadingContentType
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.MetadataTypeModel
import com.passbolt.mobile.android.ui.NewMetadataKeyToTrustModel
import com.passbolt.mobile.android.ui.TrustedKeyDeletedModel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.argumentCaptor
import org.mockito.kotlin.eq
import org.mockito.kotlin.isNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class PasswordSaveInteractorTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(jsonModelModule)
        }

    private val resourceAccessInteractor = mock<ResourceAccessInteractor>()
    private val getDefaultCreateContentTypeUseCase = mock<GetDefaultCreateContentTypeUseCase>()
    private val resourceCreateActionsInteractor = mock<ResourceCreateActionsInteractor>()

    private val interactor =
        PasswordSaveInteractor(
            resourceAccessInteractor = resourceAccessInteractor,
            getDefaultCreateContentTypeUseCase = getDefaultCreateContentTypeUseCase,
            resourceCreateActionsInteractor = resourceCreateActionsInteractor,
        )

    @Before
    fun setUp() {
        whenever { resourceAccessInteractor.canCreateResource(null) }.thenReturn(true)
        stubDefaultType(CreationContentType(V5Default, MetadataTypeModel.V5))
        stubCreationResult(Success(RESOURCE_ID, HOST))
    }

    @Test
    fun `creation not allowed at the root is refused before the default type is read or anything is created`() =
        runTest {
            whenever { resourceAccessInteractor.canCreateResource(null) }.thenReturn(false)

            assertThat(interactor.save(USER_NAME, PASSWORD, BROWSER)).isEqualTo(SaveRefused(PASSWORD_SAVE_FAILED))

            verifyNoInteractions(getDefaultCreateContentTypeUseCase, resourceCreateActionsInteractor)
        }

    @Test
    fun `a default password type that cannot be created is refused and nothing is created`() =
        runTest {
            stubDefaultType(NotPossibleNotCreateResource)

            assertThat(interactor.save(USER_NAME, PASSWORD, BROWSER)).isEqualTo(SaveRefused(PASSWORD_SAVE_FAILED))

            verifyNoInteractions(resourceCreateActionsInteractor)
        }

    @Test
    fun `the default content type for a password is asked for`() =
        runTest {
            interactor.save(USER_NAME, PASSWORD, BROWSER)

            verify(getDefaultCreateContentTypeUseCase)
                .execute(GetDefaultCreateContentTypeUseCase.Input(LeadingContentType.PASSWORD))
        }

    @Test
    fun `a website password of a v5 default type is created at the root with the host, the user name and the origin`() =
        runTest {
            assertThat(interactor.save(USER_NAME, PASSWORD, BROWSER)).isEqualTo(Saved)

            val metadata = createdMetadata(V5Default)
            assertThat(metadata.name).isEqualTo(HOST)
            assertThat(metadata.username).isEqualTo(USER_NAME)
            assertThat(metadata.uris).containsExactly(ORIGIN)
            assertThat(members(metadata.json)).containsExactly("name", "username", "uris")
        }

    @Test
    fun `a website password of a v4 default type is created with its single uri`() =
        runTest {
            stubDefaultType(CreationContentType(PasswordAndDescription, MetadataTypeModel.V4))

            assertThat(interactor.save(USER_NAME, PASSWORD, BROWSER)).isEqualTo(Saved)

            val metadata = createdMetadata(PasswordAndDescription)
            assertThat(metadata.name).isEqualTo(HOST)
            assertThat(metadata.username).isEqualTo(USER_NAME)
            assertThat(metadata.uri).isEqualTo(ORIGIN)
            assertThat(members(metadata.json)).containsExactly("name", "username", "uri")
        }

    @Test
    fun `an app password is created with the package as its name and the android app uri of that package`() =
        runTest {
            interactor.save(USER_NAME, PASSWORD, NATIVE_APP)

            val metadata = createdMetadata(V5Default)
            assertThat(metadata.name).isEqualTo(PACKAGE_NAME)
            assertThat(metadata.uris).containsExactly("androidapp://$PACKAGE_NAME")
        }

    @Test
    fun `an origin without a readable host is used as the name`() =
        runTest {
            interactor.save(USER_NAME, PASSWORD, CallerIdentity(Browser("localhost"), listOf(FINGERPRINT)))

            assertThat(createdMetadata(V5Default).name).isEqualTo("localhost")
        }

    @Test
    fun `a blank user name is left out of the metadata`() =
        runTest {
            interactor.save(" ", PASSWORD, BROWSER)

            assertThat(members(createdMetadata(V5Default).json)).containsExactly("name", "uris")
        }

    @Test
    fun `the secret holds the password and nothing else`() =
        runTest {
            interactor.save(USER_NAME, PASSWORD, BROWSER)

            val secret = createdSecret(V5Default)
            assertThat(secret.getPassword(V5Default)).isEqualTo(PASSWORD)
            assertThat(members(secret.json)).containsExactly("password")
        }

    @Test
    fun `a password with quotes, backslashes and line breaks reads back unchanged`() =
        runTest {
            interactor.save(USER_NAME, AWKWARD_PASSWORD, BROWSER)

            val secret = createdSecret(V5Default)
            assertThat(secret.getPassword(V5Default)).isEqualTo(AWKWARD_PASSWORD)
            assertThat(JsonParser.parseString(requireNotNull(secret.json)).asJsonObject["password"].asString)
                .isEqualTo(AWKWARD_PASSWORD)
        }

    @Test
    fun `every failed creation outcome is a save failure`() =
        runTest {
            creationFailures().forEach { failure ->
                stubCreationResult(failure)

                assertThat(interactor.save(USER_NAME, PASSWORD, BROWSER)).isEqualTo(SaveRefused(PASSWORD_SAVE_FAILED))
            }
        }

    @Test
    fun `a changed metadata key is reported with the key to trust`() =
        runTest {
            val keyToTrust = mock<NewMetadataKeyToTrustModel>()
            stubCreationResult(MetadataKeyModified(keyToTrust))

            assertThat(interactor.save(USER_NAME, PASSWORD, BROWSER)).isEqualTo(SaveMetadataKeyToTrust(keyToTrust))
        }

    @Test
    fun `a deleted trusted metadata key is reported with the deleted key`() =
        runTest {
            val deletedKey = TrustedKeyDeletedModel(keyFingerprint = "fingerprint", signedUsername = "ada@passbolt.com", signedName = "Ada")
            stubCreationResult(MetadataKeyDeleted(deletedKey))

            assertThat(interactor.save(USER_NAME, PASSWORD, BROWSER)).isEqualTo(SaveDeletedMetadataKey(deletedKey))
        }

    @Test
    fun `a password type the server no longer offers is reported as no longer offered`() =
        runTest {
            stubCreationResult(CannotCreateWithCurrentConfig)

            assertThat(interactor.save(USER_NAME, PASSWORD, BROWSER)).isEqualTo(SaveTypeNoLongerOffered)
        }

    private fun stubDefaultType(output: GetDefaultCreateContentTypeUseCase.Output) {
        whenever { getDefaultCreateContentTypeUseCase.execute(any()) }.thenReturn(output)
    }

    private fun stubCreationResult(result: ResourceCreateActionResult) {
        whenever { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
            .thenReturn(flowOf(result))
    }

    private suspend fun createdMetadata(contentType: ContentType): MetadataJsonModel =
        argumentCaptor<MetadataJsonModel>().run {
            verify(resourceCreateActionsInteractor).createGenericResource(eq(contentType), isNull(), capture(), any())
            firstValue
        }

    private suspend fun createdSecret(contentType: ContentType): SecretJsonModel =
        argumentCaptor<SecretJsonModel>().run {
            verify(resourceCreateActionsInteractor).createGenericResource(eq(contentType), isNull(), any(), capture())
            firstValue
        }

    private fun members(json: String?): Set<String> = JsonParser.parseString(requireNotNull(json)).asJsonObject.keySet()

    private fun creationFailures(): List<ResourceCreateActionResult> =
        listOf(
            Failure("server"),
            CryptoFailure("crypto"),
            JsonSchemaValidationFailure(SchemaEntity.SECRET),
            FetchFailure,
            Unauthorized,
            ShareFailure("share"),
            SimulateShareFailure("simulate"),
            PermissionsDrifted,
            MetadataKeyVerificationFailure,
        )

    private companion object {
        private const val HOST = "login.example.com"
        private const val ORIGIN = "https://$HOST"
        private const val PACKAGE_NAME = "com.example.app"
        private const val USER_NAME = "ada@passbolt.com"
        private const val PASSWORD = "correct horse battery staple"
        private const val AWKWARD_PASSWORD = "p\"a\\ss'w\no/r\td\\\"{}\$1"
        private const val FINGERPRINT =
            "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        private val BROWSER = CallerIdentity(Browser(ORIGIN), listOf(FINGERPRINT))
        private val NATIVE_APP = CallerIdentity(NativeApp(PACKAGE_NAME, "apk-key-hash"), listOf(FINGERPRINT))
    }
}
