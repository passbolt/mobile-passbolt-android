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

package com.passbolt.mobile.android.domain.resources.usecase

import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.core.passphrasememorycache.PotentialPassphrase
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.privatekey.PrivateKeyRepository
import com.passbolt.mobile.android.domain.resources.usecase.db.GetLocalResourcePermissionsUseCase
import com.passbolt.mobile.android.domain.resources.usecase.db.GetLocalResourceUseCase
import com.passbolt.mobile.android.domain.secrets.parser.SecretTypeMarkerValidator
import com.passbolt.mobile.android.domain.secrets.usecase.decrypt.SecretInteractor
import com.passbolt.mobile.android.domain.share.model.ShareChanges
import com.passbolt.mobile.android.domain.share.model.ShareRecipient
import com.passbolt.mobile.android.domain.users.usecase.GetLocalUserUseCase
import com.passbolt.mobile.android.gopenpgp.OpenPgp
import com.passbolt.mobile.android.mappers.SharePermissionsModelMapper
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PasswordString
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyNoInteractions
import kotlin.test.assertIs

@ExperimentalCoroutinesApi
class ResourceShareInteractorSecretTypeMarkerTest {
    private val simulateShareUseCase = mock<SimulateShareResourceUseCase>()
    private val shareResourceUseCase = mock<ShareResourceUseCase>()
    private val secretInteractor = mock<SecretInteractor>()
    private val sharePermissionsModelMapper = mock<SharePermissionsModelMapper>()
    private val getLocalResourceUseCase = mock<GetLocalResourceUseCase>()
    private val passphraseMemoryCache = mock<PassphraseMemoryCache>()
    private val openPgp = mock<OpenPgp>()

    private val interactor =
        ResourceShareInteractor(
            getLocalResourcePermissionsUseCase = mock<GetLocalResourcePermissionsUseCase>(),
            getLocalUserUseCase = mock<GetLocalUserUseCase>(),
            simulateShareUseCase = simulateShareUseCase,
            shareResourceUseCase = shareResourceUseCase,
            getSelectedAccountUseCase = mock<GetSelectedAccountUseCase>(),
            privateKeyRepository = mock<PrivateKeyRepository>(),
            secretInteractor = secretInteractor,
            openPgp = openPgp,
            passphraseMemoryCache = passphraseMemoryCache,
            sharePermissionsModelMapper = sharePermissionsModelMapper,
            getLocalResourceUseCase = getLocalResourceUseCase,
            secretTypeMarkerValidator = SecretTypeMarkerValidator(),
        )

    @Before
    fun setUp() {
        sharePermissionsModelMapper.stub {
            on { mapForSimulation(any(), any(), any()) } doReturn emptyList()
        }
        simulateShareUseCase.stub {
            on { execute(any()) } doReturn
                SimulateShareResourceUseCase.Output.Success(
                    ShareChanges(
                        added = listOf(ShareRecipient(RECIPIENT_ID)),
                        removed = emptyList(),
                    ),
                )
        }
        passphraseMemoryCache.stub {
            on { get() } doReturn PotentialPassphrase.PassphraseNotPresent()
        }
    }

    @Test
    fun `passkey secret of a v5 password string resource is not shared`() =
        runTest {
            stubResource(resourceSlug = V5PasswordString.slug, decryptedSecret = PASSKEY_SECRET)

            val result = share()

            assertIs<ResourceShareInteractor.Output.SecretDecryptFailure>(result)
            verifyNoInteractions(passphraseMemoryCache)
            verifyNoInteractions(openPgp)
            verifyNoInteractions(shareResourceUseCase)
        }

    @Test
    fun `passkey secret of a v4 password string resource is not shared`() =
        runTest {
            stubResource(resourceSlug = PasswordString.slug, decryptedSecret = PASSKEY_SECRET)

            val result = share()

            assertIs<ResourceShareInteractor.Output.SecretDecryptFailure>(result)
            verifyNoInteractions(passphraseMemoryCache)
            verifyNoInteractions(openPgp)
            verifyNoInteractions(shareResourceUseCase)
        }

    @Test
    fun `plain password of a v5 password string resource passes the type marker check`() =
        runTest {
            stubResource(resourceSlug = V5PasswordString.slug, decryptedSecret = "p4ssword")

            val result = share()

            assertIs<ResourceShareInteractor.Output.Unauthorized>(result)
        }

    @Test
    fun `passkey secret of a v5 passkey resource passes the type marker check`() =
        runTest {
            stubResource(resourceSlug = V5Passkey.slug, decryptedSecret = PASSKEY_SECRET)

            val result = share()

            assertIs<ResourceShareInteractor.Output.Unauthorized>(result)
        }

    private suspend fun share(): ResourceShareInteractor.Output =
        interactor.simulateAndShareResource(
            resourceId = RESOURCE_ID,
            recipients = emptyList(),
            existingPermissions = emptyList(),
        )

    private fun stubResource(
        resourceSlug: String,
        decryptedSecret: String,
    ) {
        val resource = mock<ResourceUiModel> { on { slug } doReturn resourceSlug }
        getLocalResourceUseCase.stub {
            on { execute(GetLocalResourceUseCase.Input(RESOURCE_ID)) } doReturn GetLocalResourceUseCase.Output(resource)
        }
        secretInteractor.stub {
            on { fetchAndDecrypt(RESOURCE_ID) } doReturn SecretInteractor.Output.Success(decryptedSecret)
        }
    }

    private companion object {
        private const val RESOURCE_ID = "resource-id"
        private const val RECIPIENT_ID = "recipient-id"

        private const val PASSKEY_SECRET =
            """{"object_type":"PASSBOLT_SECRET_DATA","resource_type_slug":"v5-passkey","username":"ada@example.com",""" +
                """"passkey":{"rp_id":"example.com","credential_id":"Y3JlZGVudGlhbC1pZC0wMQ","algorithm":-7,""" +
                """"private_key":"MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw"}}"""
    }
}
