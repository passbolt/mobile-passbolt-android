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
import com.passbolt.mobile.android.core.webauthn.ParseResult.Malformed
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.ParseResult.RelyingPartyIdMissing
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteria
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteriaParser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountDataUseCase
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.Accepted
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.AlgorithmNotSupported
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.CrossPlatformAuthenticatorRequired
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.LargeBlobRequired
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIdIsPublicSuffix
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIsOwnServer
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyTypeOfferedUseCase
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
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
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import java.time.ZonedDateTime

class PasskeyBeginPhaseResolverTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                module {
                    single { mock<IsPasskeyTypeOfferedUseCase>() }
                    single { mock<IsPasskeyProviderEnabledUseCase>() }
                    single { mock<GetSelectedAccountDataUseCase>() }
                    single { mock<ResourceAccessInteractor>() }
                    single { mock<PasskeyMatchCriteriaParser>() }
                    single { mock<OwnServerMatcher>() }
                    single { mock<PasskeyCandidatesProvider>() }
                    single { mock<PasskeyCreationRequestChecker>() }
                    singleOf(::PasskeyBeginPhaseResolver)
                },
            )
        }

    private val isPasskeyTypeOfferedUseCase: IsPasskeyTypeOfferedUseCase by inject()
    private val isPasskeyProviderEnabledUseCase: IsPasskeyProviderEnabledUseCase by inject()
    private val getSelectedAccountDataUseCase: GetSelectedAccountDataUseCase by inject()
    private val resourceAccessInteractor: ResourceAccessInteractor by inject()
    private val passkeyMatchCriteriaParser: PasskeyMatchCriteriaParser by inject()
    private val ownServerMatcher: OwnServerMatcher by inject()
    private val passkeyCandidatesProvider: PasskeyCandidatesProvider by inject()
    private val passkeyCreationRequestChecker: PasskeyCreationRequestChecker by inject()
    private val resolver: PasskeyBeginPhaseResolver by inject()

    @Before
    fun setUp() {
        whenever { isPasskeyTypeOfferedUseCase.execute(Unit) }
            .thenReturn(IsPasskeyTypeOfferedUseCase.Output(isOffered = true))
        whenever { isPasskeyProviderEnabledUseCase.execute(Unit) }.thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = true))
        whenever(getSelectedAccountDataUseCase.execute(Unit)).thenReturn(accountData(email = ACCOUNT_EMAIL))
        whenever { resourceAccessInteractor.canCreateV5Resource(null) }.thenReturn(true)
        whenever(ownServerMatcher.matches(any())).thenReturn(false)
        whenever(passkeyCreationRequestChecker.check(any(), any())).thenReturn(Accepted(mock()))
    }

    @Test
    fun `a server that does not offer the passkey type gives no entries and no create entry`() =
        runTest {
            whenever(isPasskeyTypeOfferedUseCase.execute(Unit))
                .thenReturn(IsPasskeyTypeOfferedUseCase.Output(isOffered = false))

            assertThat(resolver.passkeyEntries(listOf(OPTION_A), CALLER)).isEmpty()
            assertThat(resolver.createEntryAccountEmail(CREATION_REQUEST, CALLER)).isNull()
            verify(passkeyCandidatesProvider, never()).passkeysMatching(any())
            verifyNoInteractions(passkeyCreationRequestChecker)
        }

    @Test
    fun `passkeys turned off by the administrator give no entries and the local passkeys are not consulted`() =
        runTest {
            whenever(isPasskeyProviderEnabledUseCase.execute(Unit))
                .thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = false))

            assertThat(resolver.passkeyEntries(listOf(OPTION_A, OPTION_B), CALLER)).isEmpty()
            verifyNoInteractions(passkeyMatchCriteriaParser, passkeyCandidatesProvider)
        }

    @Test
    fun `passkeys turned off by the administrator give no create entry and the request is not checked`() =
        runTest {
            whenever(isPasskeyProviderEnabledUseCase.execute(Unit))
                .thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = false))

            assertThat(resolver.createEntryAccountEmail(CREATION_REQUEST, CALLER)).isNull()
            assertThat(resolver.createEntryAccountEmail(CREATION_REQUEST, caller = null)).isNull()
            verifyNoInteractions(passkeyCreationRequestChecker, resourceAccessInteractor)
        }

    @Test
    fun `matching passkeys become entries of their option, not auto-selected without an allow list`() =
        runTest {
            val criteria = PasskeyMatchCriteria("example.com", emptyList())
            val a = candidate("a")
            val b = candidate("b")
            whenever(passkeyMatchCriteriaParser.parse(OPTION_A.requestJson, CALLER)).thenReturn(Parsed(criteria))
            whenever(passkeyCandidatesProvider.passkeysMatching(criteria)).thenReturn(listOf(a, b))

            val entries = resolver.passkeyEntries(listOf(OPTION_A), CALLER)

            assertThat(entries)
                .containsExactly(
                    PasskeyEntry(OPTION_A.id, a, isAutoSelectAllowed = false),
                    PasskeyEntry(OPTION_A.id, b, isAutoSelectAllowed = false),
                ).inOrder()
        }

    @Test
    fun `the only match of an allow list is auto-selected`() =
        runTest {
            val criteria = PasskeyMatchCriteria("example.com", listOf(CREDENTIAL_A, CREDENTIAL_B))
            val a = candidate("a")
            whenever(passkeyMatchCriteriaParser.parse(OPTION_A.requestJson, CALLER)).thenReturn(Parsed(criteria))
            whenever(passkeyCandidatesProvider.passkeysMatching(criteria)).thenReturn(listOf(a))

            assertThat(resolver.passkeyEntries(listOf(OPTION_A), CALLER))
                .containsExactly(PasskeyEntry(OPTION_A.id, a, isAutoSelectAllowed = true))
        }

    @Test
    fun `several matches of an allow list are not auto-selected`() =
        runTest {
            val criteria = PasskeyMatchCriteria("example.com", listOf(CREDENTIAL_A, CREDENTIAL_B))
            val a = candidate("a")
            val b = candidate("b")
            whenever(passkeyMatchCriteriaParser.parse(OPTION_A.requestJson, CALLER)).thenReturn(Parsed(criteria))
            whenever(passkeyCandidatesProvider.passkeysMatching(criteria)).thenReturn(listOf(a, b))

            val entries = resolver.passkeyEntries(listOf(OPTION_A), CALLER)

            assertThat(entries.map { it.isAutoSelectAllowed }).containsExactly(false, false)
        }

    @Test
    fun `a malformed option is skipped and the other options are still answered`() =
        runTest {
            val criteria = PasskeyMatchCriteria("example.com", emptyList())
            val a = candidate("a")
            whenever(passkeyMatchCriteriaParser.parse(OPTION_A.requestJson, CALLER)).thenReturn(Malformed)
            whenever(passkeyMatchCriteriaParser.parse(OPTION_B.requestJson, CALLER)).thenReturn(Parsed(criteria))
            whenever(passkeyCandidatesProvider.passkeysMatching(criteria)).thenReturn(listOf(a))

            assertThat(resolver.passkeyEntries(listOf(OPTION_A, OPTION_B), CALLER))
                .containsExactly(PasskeyEntry(OPTION_B.id, a, isAutoSelectAllowed = false))
        }

    @Test
    fun `an option without a relying party id is skipped`() =
        runTest {
            whenever(passkeyMatchCriteriaParser.parse(OPTION_A.requestJson, CALLER)).thenReturn(RelyingPartyIdMissing)

            assertThat(resolver.passkeyEntries(listOf(OPTION_A), CALLER)).isEmpty()
            verify(passkeyCandidatesProvider, never()).passkeysMatching(any())
        }

    @Test
    fun `an option for the selected account's server gives no entries and the local passkeys are not consulted`() =
        runTest {
            val criteria = PasskeyMatchCriteria("passbolt.example.com", emptyList())
            whenever(passkeyMatchCriteriaParser.parse(OPTION_A.requestJson, CALLER)).thenReturn(Parsed(criteria))
            whenever(ownServerMatcher.matches("passbolt.example.com")).thenReturn(true)

            assertThat(resolver.passkeyEntries(listOf(OPTION_A), CALLER)).isEmpty()
            verify(passkeyCandidatesProvider, never()).passkeysMatching(any())
        }

    @Test
    fun `the create entry is labelled with the selected account's email when creation is allowed at the root`() =
        runTest {
            assertThat(resolver.createEntryAccountEmail(CREATION_REQUEST, CALLER)).isEqualTo(ACCOUNT_EMAIL)
            verify(passkeyCreationRequestChecker).check(CREATION_REQUEST, CALLER)
            verify(resourceAccessInteractor).canCreateV5Resource(null)
        }

    @Test
    fun `no create entry for a creation request the checks do not accept, and the root permission is not consulted`() =
        runTest {
            listOf(
                RelyingPartyIdIsPublicSuffix,
                AlgorithmNotSupported,
                CrossPlatformAuthenticatorRequired,
                LargeBlobRequired,
                RelyingPartyIsOwnServer,
                PasskeyCreationRequestCheck.Malformed,
                PasskeyCreationRequestCheck.RelyingPartyIdMissing,
            ).forEach { check ->
                whenever(passkeyCreationRequestChecker.check(any(), any())).thenReturn(check)

                assertThat(resolver.createEntryAccountEmail(CREATION_REQUEST, CALLER)).isNull()
            }
            verify(resourceAccessInteractor, never()).canCreateV5Resource(anyOrNull())
        }

    @Test
    fun `a caller that is not known gets the create entry, its request is checked once the entry is picked`() =
        runTest {
            assertThat(resolver.createEntryAccountEmail(CREATION_REQUEST, null)).isEqualTo(ACCOUNT_EMAIL)
            verifyNoInteractions(passkeyCreationRequestChecker)
        }

    @Test
    fun `no create entry when the account cannot create resources at the root`() =
        runTest {
            whenever(resourceAccessInteractor.canCreateV5Resource(null)).thenReturn(false)

            assertThat(resolver.createEntryAccountEmail(CREATION_REQUEST, CALLER)).isNull()
        }

    @Test
    fun `no create entry when the selected account has no email`() =
        runTest {
            whenever(getSelectedAccountDataUseCase.execute(Unit)).thenReturn(accountData(email = null))

            assertThat(resolver.createEntryAccountEmail(CREATION_REQUEST, CALLER)).isNull()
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
        PasskeyCandidate(
            resource = resource(resourceId),
            name = "Example",
            rpId = "example.com",
            credentialId = CREDENTIAL_A,
            userName = "",
            userHandle = "dXNlci1oYW5kbGU",
        )

    private fun resource(resourceId: String) =
        ResourceUiModel(
            resourceId = resourceId,
            resourceTypeId = "resource-type-id",
            slug = V5Passkey.slug,
            folderId = null,
            permission = ResourcePermission.READ,
            favouriteId = null,
            modified = ZonedDateTime.now(),
            expiry = null,
            metadataKeyId = null,
            metadataKeyType = null,
            metadataJsonModel = MetadataJsonModel("{}"),
        )

    private companion object {
        private const val ACCOUNT_EMAIL = "ada@passbolt.com"
        private const val CREATION_REQUEST = """{"rp":{"id":"example.com"},"user":{"id":"dXNlci0x"},"challenge":"AAECAw"}"""
        private const val CREDENTIAL_A = "Y3JlZGVudGlhbC1h"
        private const val CREDENTIAL_B = "Y3JlZGVudGlhbC1i"
        private val OPTION_A = PasskeyGetOption("option-a", """{"rpId":"example.com"}""")
        private val OPTION_B = PasskeyGetOption("option-b", """{"rpId":"example.com","allowCredentials":[]}""")
        private val CALLER = WebAuthnCaller.NativeApp("com.example.app", "apk-key-hash")
    }
}
