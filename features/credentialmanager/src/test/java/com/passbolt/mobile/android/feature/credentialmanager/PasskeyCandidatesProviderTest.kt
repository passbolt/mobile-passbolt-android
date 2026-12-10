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
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteria
import com.passbolt.mobile.android.domain.resources.usecase.db.GetLocalResourcesUseCase
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.ZonedDateTime

class PasskeyCandidatesProviderTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testCredentialManagerModule)
        }

    private val getLocalResourcesUseCase: GetLocalResourcesUseCase by inject()
    private val provider: PasskeyCandidatesProvider by inject()

    @Test
    fun `only the passkeys of the requested relying party are returned, in the stored order`() =
        runTest {
            val a = passkey("a", rpId = "example.com", credentialId = CREDENTIAL_A)
            val b = passkey("b", rpId = "login.example.com", credentialId = CREDENTIAL_B)
            val c = passkey("c", rpId = "example.com", credentialId = CREDENTIAL_C)
            localPasskeys(a, b, c)

            val matching = provider.passkeysMatching(PasskeyMatchCriteria("example.com", emptyList()))

            assertThat(matching.map { it.resource }).containsExactly(a, c).inOrder()
        }

    @Test
    fun `allowed credential ids narrow the result`() =
        runTest {
            val a = passkey("a", rpId = "example.com", credentialId = CREDENTIAL_A)
            val c = passkey("c", rpId = "example.com", credentialId = CREDENTIAL_C)
            localPasskeys(a, c)

            val matching = provider.passkeysMatching(PasskeyMatchCriteria("example.com", listOf(CREDENTIAL_C, CREDENTIAL_D)))

            assertThat(matching.map { it.resource }).containsExactly(c)
        }

    @Test
    fun `passkeys with incomplete metadata are skipped`() =
        runTest {
            val incomplete = passkey("incomplete", rpId = "example.com", credentialId = null)
            val a = passkey("a", rpId = "example.com", credentialId = CREDENTIAL_A)
            localPasskeys(incomplete, a)

            val matching = provider.passkeysMatching(PasskeyMatchCriteria("example.com", emptyList()))

            assertThat(matching.map { it.resource }).containsExactly(a)
        }

    @Test
    fun `a passkey whose relying party id is not exactly the requested one is not offered`() =
        runTest {
            val upperCase = passkey("upper", rpId = "Example.com", credentialId = CREDENTIAL_A)
            val subdomain = passkey("subdomain", rpId = "login.example.com", credentialId = CREDENTIAL_B)
            val withPath = passkey("path", rpId = "example.com/login", credentialId = CREDENTIAL_C)
            val withPort = passkey("port", rpId = "example.com:8443", credentialId = CREDENTIAL_D)
            localPasskeys(upperCase, subdomain, withPath, withPort)

            assertThat(provider.passkeysMatching(PasskeyMatchCriteria("example.com", emptyList()))).isEmpty()
        }

    @Test
    fun `a passkey is offered by its relying party id whatever its uri`() =
        runTest {
            val a = passkey("a", rpId = "example.com", uri = "http://other.example/login", credentialId = CREDENTIAL_A)
            localPasskeys(a)

            val matching = provider.passkeysMatching(PasskeyMatchCriteria("example.com", emptyList()))

            assertThat(matching.map { it.resource }).containsExactly(a)
        }

    @Test
    fun `no local passkeys give no candidates`() =
        runTest {
            localPasskeys()

            assertThat(provider.passkeysMatching(PasskeyMatchCriteria("example.com", emptyList()))).isEmpty()
        }

    @Test
    fun `only resources of the passkey content type are requested`() =
        runTest {
            localPasskeys()

            provider.passkeysMatching(PasskeyMatchCriteria("example.com", emptyList()))

            verify(getLocalResourcesUseCase).execute(GetLocalResourcesUseCase.Input(slugs = setOf(V5Passkey.slug)))
        }

    @Test
    fun `a local passkey is resolved by its resource id`() =
        runTest {
            val a = passkey("a", rpId = "example.com", credentialId = CREDENTIAL_A)
            val b = passkey("b", rpId = "login.example.com", credentialId = CREDENTIAL_B)
            localPasskeys(a, b)

            assertThat(provider.passkeyById("b")?.resource).isEqualTo(b)
        }

    @Test
    fun `an unknown resource id resolves to no passkey`() =
        runTest {
            localPasskeys(passkey("a", rpId = "example.com", credentialId = CREDENTIAL_A))

            assertThat(provider.passkeyById("unknown")).isNull()
        }

    @Test
    fun `a passkey with incomplete metadata resolves to no passkey`() =
        runTest {
            localPasskeys(passkey("incomplete", rpId = "example.com", credentialId = null))

            assertThat(provider.passkeyById("incomplete")).isNull()
        }

    private suspend fun localPasskeys(vararg passkeys: ResourceUiModel) {
        whenever(getLocalResourcesUseCase.execute(PASSKEYS_QUERY))
            .thenReturn(GetLocalResourcesUseCase.Output(passkeys.toList()))
    }

    private fun passkey(
        resourceId: String,
        rpId: String = "example.com",
        credentialId: String?,
        uri: String = "https://$rpId",
    ) = ResourceUiModel(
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
        metadataJsonModel = MetadataJsonModel(passkeyMetadata(rpId, uri, credentialId)),
    )

    private fun passkeyMetadata(
        rpId: String,
        uri: String,
        credentialId: String?,
    ): String =
        listOf(
            """"object_type":"PASSBOLT_RESOURCE_METADATA"""",
            """"name":"Example"""",
            """"username":"ada@passbolt.com"""",
            """"uris":["$uri"]""",
            """"passkey":${passkeyMembers(rpId, credentialId)}""",
        ).joinToString(",", "{", "}")

    private fun passkeyMembers(
        rpId: String,
        credentialId: String?,
    ): String =
        listOfNotNull(
            """"rp_id":"$rpId"""",
            credentialId?.let { """"credential_id":"$it"""" },
            """"user_handle":"dXNlci1oYW5kbGU"""",
            """"prf_support":true""",
        ).joinToString(",", "{", "}")

    private companion object {
        private const val CREDENTIAL_A = "Y3JlZGVudGlhbC1h"
        private const val CREDENTIAL_B = "Y3JlZGVudGlhbC1i"
        private const val CREDENTIAL_C = "Y3JlZGVudGlhbC1j"
        private const val CREDENTIAL_D = "Y3JlZGVudGlhbC1k"
        private val PASSKEYS_QUERY = GetLocalResourcesUseCase.Input(slugs = setOf(V5Passkey.slug))
    }
}
