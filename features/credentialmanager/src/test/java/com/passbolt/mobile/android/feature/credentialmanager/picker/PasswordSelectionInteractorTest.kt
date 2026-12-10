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
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractor.Companion.JSON_SECRET_LABEL
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractorFactory
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.DecryptionFailure
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.FetchFailure
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.Success
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.Unauthorized
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.PasswordCandidate
import com.passbolt.mobile.android.feature.credentialmanager.PasswordCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.PasswordMatchCriteria
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.AndroidApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.WebOrigin
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_DECRYPTION_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_MISSING
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.Selected
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.SelectionNoLongerMatching
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.SelectionRefused
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.supportedresourceTypes.ContentType
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.time.ZonedDateTime

class PasswordSelectionInteractorTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(jsonModelModule)
        }

    private val passwordCandidatesProvider = mock<PasswordCandidatesProvider>()
    private val secretPropertiesActionsInteractorFactory = mock<SecretPropertiesActionsInteractorFactory>()
    private val secretPropertiesActionsInteractor = mock<SecretPropertiesActionsInteractor>()

    private val interactor =
        PasswordSelectionInteractor(
            passwordCandidatesProvider = passwordCandidatesProvider,
            secretPropertiesActionsInteractorFactory = secretPropertiesActionsInteractorFactory,
        )

    @Before
    fun setUp() {
        stubMatchingPassword(candidate())
        whenever(secretPropertiesActionsInteractorFactory.create(any())).thenReturn(secretPropertiesActionsInteractor)
        stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel("""{"password":"$PASSWORD"}""")))
    }

    @Test
    fun `a password that no longer matches the request is reported without fetching its secret`() =
        runTest {
            stubMatchingPassword(null)

            assertThat(interactor.select(RESOURCE_ID, emptySet(), BROWSER)).isEqualTo(SelectionNoLongerMatching)

            verifyNoInteractions(secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `the password is matched again by its id against the web origin of a privileged browser`() =
        runTest {
            interactor.select(RESOURCE_ID, emptySet(), BROWSER)

            verify(passwordCandidatesProvider)
                .matchingPasswordById(RESOURCE_ID, PasswordMatchCriteria(WebOrigin(ORIGIN), emptySet()))
        }

    @Test
    fun `the password is matched again by its id against the package of a native app`() =
        runTest {
            interactor.select(RESOURCE_ID, emptySet(), NATIVE_APP)

            verify(passwordCandidatesProvider)
                .matchingPasswordById(RESOURCE_ID, PasswordMatchCriteria(AndroidApp(PACKAGE_NAME), emptySet()))
        }

    @Test
    fun `the allowed user names of the request are checked again`() =
        runTest {
            interactor.select(RESOURCE_ID, setOf(USER_NAME), BROWSER)

            verify(passwordCandidatesProvider)
                .matchingPasswordById(RESOURCE_ID, PasswordMatchCriteria(WebOrigin(ORIGIN), setOf(USER_NAME)))
        }

    @Test
    fun `a matching password is returned with its user name after its secret was fetched`() =
        runTest {
            val candidate = candidate()
            stubMatchingPassword(candidate)

            val selection = interactor.select(RESOURCE_ID, emptySet(), BROWSER)

            assertThat((selection as Selected).userName).isEqualTo(USER_NAME)
            assertThat(selection.password).isEqualTo(PASSWORD)
            verify(secretPropertiesActionsInteractorFactory).create(candidate.resource)
        }

    @Test
    fun `a password without a user name is returned with an empty id`() =
        runTest {
            stubMatchingPassword(candidate(userName = ""))

            val selection = interactor.select(RESOURCE_ID, emptySet(), BROWSER)

            assertThat((selection as Selected).userName).isEmpty()
            assertThat(selection.password).isEqualTo(PASSWORD)
        }

    @Test
    fun `a simple password type returns the whole secret as the password`() =
        runTest {
            stubMatchingPassword(candidate(contentType = PasswordString))
            stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(PASSWORD)))

            val selection = interactor.select(RESOURCE_ID, emptySet(), BROWSER)

            assertThat((selection as Selected).password).isEqualTo(PASSWORD)
        }

    @Test
    fun `a secret that cannot be fetched is refused as a fetch failure`() =
        runTest {
            stubDecryptedSecret(FetchFailure())

            assertThat(interactor.select(RESOURCE_ID, emptySet(), BROWSER)).isEqualTo(SelectionRefused(PASSWORD_FETCH_FAILURE))
        }

    @Test
    fun `a session that is not valid to fetch the secret is refused as a fetch failure`() =
        runTest {
            stubDecryptedSecret(Unauthorized())

            assertThat(interactor.select(RESOURCE_ID, emptySet(), BROWSER)).isEqualTo(SelectionRefused(PASSWORD_FETCH_FAILURE))
        }

    @Test
    fun `a secret that cannot be decrypted is refused as a decryption failure`() =
        runTest {
            stubDecryptedSecret(DecryptionFailure())

            val selection = interactor.select(RESOURCE_ID, emptySet(), BROWSER)

            assertThat(selection).isEqualTo(SelectionRefused(PASSWORD_DECRYPTION_FAILURE))
        }

    @Test
    fun `a secret without a password is refused as missing`() =
        runTest {
            listOf("""{"description":"note"}""", """{"password":null}""", """{"password":""}""").forEach { secretJson ->
                stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(secretJson)))

                assertThat(interactor.select(RESOURCE_ID, emptySet(), BROWSER)).isEqualTo(SelectionRefused(PASSWORD_MISSING))
            }
        }

    @Test
    fun `an empty simple password is refused as missing`() =
        runTest {
            stubMatchingPassword(candidate(contentType = PasswordString))
            listOf(null, "").forEach { secret ->
                stubDecryptedSecret(Success(JSON_SECRET_LABEL, isSecret = true, SecretJsonModel(secret)))

                assertThat(interactor.select(RESOURCE_ID, emptySet(), BROWSER)).isEqualTo(SelectionRefused(PASSWORD_MISSING))
            }
        }

    @Test
    fun `a password that still matches is selectable and its secret is not fetched to tell`() =
        runTest {
            assertThat(interactor.isSelectable(RESOURCE_ID, emptySet(), BROWSER)).isTrue()

            verifyNoInteractions(secretPropertiesActionsInteractorFactory)
        }

    @Test
    fun `a password that no longer matches is not selectable`() =
        runTest {
            stubMatchingPassword(null)

            assertThat(interactor.isSelectable(RESOURCE_ID, emptySet(), BROWSER)).isFalse()
        }

    private fun stubMatchingPassword(candidate: PasswordCandidate?) {
        wheneverBlocking { passwordCandidatesProvider.matchingPasswordById(any(), any()) }.thenReturn(candidate)
    }

    private fun stubDecryptedSecret(result: SecretPropertyActionResult<SecretJsonModel>) {
        wheneverBlocking { secretPropertiesActionsInteractor.provideDecryptedSecret() }.thenReturn(flowOf(result))
    }

    private fun candidate(
        userName: String = USER_NAME,
        contentType: ContentType = V5Default,
    ) = PasswordCandidate(
        resource = resource(contentType),
        name = "Example",
        userName = userName,
        uris = listOf(ORIGIN),
    )

    private fun resource(contentType: ContentType) =
        ResourceUiModel(
            resourceId = RESOURCE_ID,
            resourceTypeId = "resource-type-id",
            slug = contentType.slug,
            folderId = null,
            permission = ResourcePermission.READ,
            favouriteId = null,
            modified = MODIFIED,
            expiry = null,
            metadataKeyId = null,
            metadataKeyType = null,
            metadataJsonModel = MetadataJsonModel("{}"),
        )

    private companion object {
        private const val ORIGIN = "https://example.com"
        private const val PACKAGE_NAME = "com.example.app"
        private const val USER_NAME = "ada@passbolt.com"
        private const val PASSWORD = "correct horse battery staple"
        private const val FINGERPRINT =
            "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        private val MODIFIED: ZonedDateTime = ZonedDateTime.parse("2026-11-19T10:15:30Z")
        private val BROWSER = CallerIdentity(Browser(ORIGIN), listOf(FINGERPRINT))
        private val NATIVE_APP = CallerIdentity(NativeApp(PACKAGE_NAME, "apk-key-hash"), listOf(FINGERPRINT))
    }
}
