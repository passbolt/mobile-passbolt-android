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

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountDataUseCase
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.AndroidApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.WebOrigin
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import org.mockito.kotlin.any
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.time.ZonedDateTime

class PasswordBeginPhaseResolverTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                module {
                    single { mock<GetSelectedAccountUseCase>() }
                    single { mock<GetSelectedAccountDataUseCase>() }
                    single { mock<ResourceAccessInteractor>() }
                    single { mock<PasswordCandidatesProvider>() }
                    singleOf(::PasswordBeginPhaseResolver)
                },
            )
        }

    private val getSelectedAccountUseCase: GetSelectedAccountUseCase by inject()
    private val getSelectedAccountDataUseCase: GetSelectedAccountDataUseCase by inject()
    private val resourceAccessInteractor: ResourceAccessInteractor by inject()
    private val passwordCandidatesProvider: PasswordCandidatesProvider by inject()
    private val resolver: PasswordBeginPhaseResolver by inject()

    @Before
    fun setUp() {
        whenever(getSelectedAccountUseCase.execute(Unit)).thenReturn(GetSelectedAccountUseCase.Output(SELECTED_ACCOUNT))
        whenever(getSelectedAccountDataUseCase.execute(Unit)).thenReturn(accountData(email = ACCOUNT_EMAIL))
        wheneverBlocking { resourceAccessInteractor.canCreateResource(null) }.thenReturn(true)
        wheneverBlocking { passwordCandidatesProvider.passwordsMatching(any()) }.thenReturn(emptyList())
    }

    @Test
    fun `no selected account gives no entries and the local passwords are not consulted`() =
        runTest {
            whenever(getSelectedAccountUseCase.execute(Unit)).thenReturn(GetSelectedAccountUseCase.Output(null))

            assertThat(resolver.passwordEntries(listOf(OPTION_A), BROWSER)).isEmpty()
            verifyNoInteractions(passwordCandidatesProvider)
        }

    @Test
    fun `matching passwords become entries of their option`() =
        runTest {
            val a = candidate("a")
            val b = candidate("b")
            val c = candidate("c")
            whenever(passwordCandidatesProvider.passwordsMatching(PasswordMatchCriteria(WEB_ORIGIN, OPTION_A.allowedUserNames)))
                .thenReturn(listOf(a, b))
            whenever(passwordCandidatesProvider.passwordsMatching(PasswordMatchCriteria(WEB_ORIGIN, OPTION_B.allowedUserNames)))
                .thenReturn(listOf(c))

            val entries = resolver.passwordEntries(listOf(OPTION_A, OPTION_B), BROWSER)

            assertThat(entries)
                .containsExactly(
                    PasswordEntry(OPTION_A.id, a),
                    PasswordEntry(OPTION_A.id, b),
                    PasswordEntry(OPTION_B.id, c),
                ).inOrder()
        }

    @Test
    fun `a privileged browser is matched by its web origin`() =
        runTest {
            resolver.passwordEntries(listOf(OPTION_A), BROWSER)

            verify(passwordCandidatesProvider).passwordsMatching(PasswordMatchCriteria(WEB_ORIGIN, emptySet()))
        }

    @Test
    fun `a native app is matched by its package`() =
        runTest {
            resolver.passwordEntries(listOf(OPTION_A), NATIVE_APP)

            verify(passwordCandidatesProvider).passwordsMatching(PasswordMatchCriteria(AndroidApp(PACKAGE_NAME), emptySet()))
        }

    @Test
    fun `the allowed user ids of an option are forwarded as its allowed user names`() =
        runTest {
            resolver.passwordEntries(listOf(OPTION_B), BROWSER)

            verify(passwordCandidatesProvider).passwordsMatching(PasswordMatchCriteria(WEB_ORIGIN, setOf(ALLOWED_USER_NAME)))
        }

    @Test
    fun `an option gives at most twenty entries, the first of the newest first matches`() =
        runTest {
            val matching = (0 until MATCHING_PASSWORDS).map { index -> candidate("password-$index") }
            whenever(passwordCandidatesProvider.passwordsMatching(any())).thenReturn(matching)

            val entries = resolver.passwordEntries(listOf(OPTION_A), BROWSER)

            assertThat(entries.map { it.candidate }).containsExactlyElementsIn(matching.take(MAX_ENTRIES)).inOrder()
        }

    @Test
    fun `the create entry is labelled with the selected account's email when creation is allowed at the root`() =
        runTest {
            assertThat(resolver.createEntryAccountEmail(BROWSER)).isEqualTo(ACCOUNT_EMAIL)
            verify(resourceAccessInteractor).canCreateResource(null)
        }

    @Test
    fun `no create entry for a native app and nothing is consulted`() =
        runTest {
            assertThat(resolver.createEntryAccountEmail(NATIVE_APP)).isNull()
            verifyNoInteractions(getSelectedAccountUseCase, resourceAccessInteractor, getSelectedAccountDataUseCase)
        }

    @Test
    fun `a caller that is not known yet is still offered the create entry`() =
        runTest {
            assertThat(resolver.createEntryAccountEmail(null)).isEqualTo(ACCOUNT_EMAIL)
        }

    @Test
    fun `no create entry without a selected account`() =
        runTest {
            whenever(getSelectedAccountUseCase.execute(Unit)).thenReturn(GetSelectedAccountUseCase.Output(null))

            assertThat(resolver.createEntryAccountEmail(BROWSER)).isNull()
            verifyNoInteractions(resourceAccessInteractor, getSelectedAccountDataUseCase)
        }

    @Test
    fun `no create entry when the account cannot create resources at the root`() =
        runTest {
            whenever(resourceAccessInteractor.canCreateResource(null)).thenReturn(false)

            assertThat(resolver.createEntryAccountEmail(BROWSER)).isNull()
        }

    @Test
    fun `no create entry when the selected account has no email`() =
        runTest {
            whenever(getSelectedAccountDataUseCase.execute(Unit)).thenReturn(accountData(email = null))

            assertThat(resolver.createEntryAccountEmail(BROWSER)).isNull()
        }

    private fun accountData(email: String?) =
        GetSelectedAccountDataUseCase.Output(
            firstName = "First",
            lastName = "Last",
            email = email,
            avatarUrl = null,
            url = "https://passbolt.example.com",
            serverId = null,
            label = null,
            role = null,
        )

    private fun candidate(resourceId: String) =
        PasswordCandidate(
            resource = resource(resourceId),
            name = "Example",
            userName = "ada@passbolt.com",
            uris = listOf(ORIGIN),
        )

    private fun resource(resourceId: String) =
        ResourceUiModel(
            resourceId = resourceId,
            resourceTypeId = "resource-type-id",
            slug = V5Default.slug,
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
        private const val SELECTED_ACCOUNT = "user-id"
        private const val ACCOUNT_EMAIL = "ada@passbolt.com"
        private const val ORIGIN = "https://example.com"
        private const val PACKAGE_NAME = "com.example.app"
        private const val ALLOWED_USER_NAME = "grace@passbolt.com"
        private const val MATCHING_PASSWORDS = 25
        private const val MAX_ENTRIES = 20
        private val MODIFIED: ZonedDateTime = ZonedDateTime.parse("2026-11-19T10:15:30Z")
        private val WEB_ORIGIN = WebOrigin(ORIGIN)
        private val OPTION_A = PasswordGetOption("option-a", emptySet())
        private val OPTION_B = PasswordGetOption("option-b", setOf(ALLOWED_USER_NAME))
        private val BROWSER = Browser(ORIGIN)
        private val NATIVE_APP = NativeApp(PACKAGE_NAME, "apk-key-hash")
    }
}
