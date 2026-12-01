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

package com.passbolt.mobile.android.domain.resources.actions

import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import com.passbolt.mobile.android.commontest.session.validSessionTestModule
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.DecryptionFailure
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.Success
import com.passbolt.mobile.android.domain.secrets.parser.SecretParser
import com.passbolt.mobile.android.domain.secrets.parser.SecretTypeMarkerValidator
import com.passbolt.mobile.android.domain.secrets.usecase.decrypt.SecretInteractor
import com.passbolt.mobile.android.serializers.gson.validation.JsonSchemaValidationRunner
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PasswordString
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.single
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub

@ExperimentalCoroutinesApi
class SecretPropertiesActionsInteractorTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                module {
                    single { Gson() }
                    single { mock<SecretInteractor>() }
                    single { mock<JsonSchemaValidationRunner>() }
                    singleOf(::SecretTypeMarkerValidator)
                    singleOf(::SecretParser)
                },
                validSessionTestModule,
            )
        }

    @Before
    fun setUp() {
        get<JsonSchemaValidationRunner>().stub {
            on { isSecretValid(anyOrNull(), any()) } doReturn true
        }
    }

    @Test
    fun `whole secret of a passkey relabelled as v5 password string is not provided`() =
        runTest {
            val interactor = interactorFor(resourceSlug = V5PasswordString.slug, decryptedSecret = PASSKEY_SECRET)

            val result = interactor.provideDecryptedSecret().single()

            assertThat(result).isInstanceOf(DecryptionFailure::class.java)
        }

    @Test
    fun `password of a passkey relabelled as v5 password string is not provided`() =
        runTest {
            val interactor = interactorFor(resourceSlug = V5PasswordString.slug, decryptedSecret = PASSKEY_SECRET)

            val result = interactor.providePassword().single()

            assertThat(result).isInstanceOf(DecryptionFailure::class.java)
        }

    @Test
    fun `password of a passkey relabelled as v4 password string is not provided`() =
        runTest {
            val interactor = interactorFor(resourceSlug = PasswordString.slug, decryptedSecret = PASSKEY_SECRET)

            val result = interactor.providePassword().single()

            assertThat(result).isInstanceOf(DecryptionFailure::class.java)
        }

    @Test
    fun `note of a passkey relabelled as v5 password string is not provided`() =
        runTest {
            val interactor = interactorFor(resourceSlug = V5PasswordString.slug, decryptedSecret = PASSKEY_SECRET)

            val result = interactor.provideNote().single()

            assertThat(result).isInstanceOf(DecryptionFailure::class.java)
        }

    @Test
    fun `totp of a passkey relabelled as v5 password string is not provided`() =
        runTest {
            val interactor = interactorFor(resourceSlug = V5PasswordString.slug, decryptedSecret = PASSKEY_SECRET)

            val result = interactor.provideOtp().single()

            assertThat(result).isInstanceOf(DecryptionFailure::class.java)
        }

    @Test
    fun `custom fields of a passkey relabelled as v5 password string are not provided`() =
        runTest {
            val interactor = interactorFor(resourceSlug = V5PasswordString.slug, decryptedSecret = PASSKEY_SECRET)

            val result = interactor.provideCustomFields().single()

            assertThat(result).isInstanceOf(DecryptionFailure::class.java)
        }

    @Test
    fun `pin code of a passkey relabelled as v5 password string is not provided`() =
        runTest {
            val interactor = interactorFor(resourceSlug = V5PasswordString.slug, decryptedSecret = PASSKEY_SECRET)

            val result = interactor.providePinCode().single()

            assertThat(result).isInstanceOf(DecryptionFailure::class.java)
        }

    @Test
    fun `plain password of a v5 password string resource is provided`() =
        runTest {
            val interactor = interactorFor(resourceSlug = V5PasswordString.slug, decryptedSecret = PLAIN_PASSWORD)

            val result = interactor.providePassword().single()

            assertThat((result as Success).result).isEqualTo(PLAIN_PASSWORD)
        }

    private fun interactorFor(
        resourceSlug: String,
        decryptedSecret: String,
    ): SecretPropertiesActionsInteractor {
        get<SecretInteractor>().stub {
            on { fetchAndDecrypt(RESOURCE_ID) } doReturn SecretInteractor.Output.Success(decryptedSecret)
        }
        val resource =
            mock<ResourceUiModel> {
                on { resourceId } doReturn RESOURCE_ID
                on { slug } doReturn resourceSlug
            }
        return SecretPropertiesActionsInteractor(
            resource = resource,
            secretParser = get(),
            secretInteractor = get(),
        )
    }

    private companion object {
        private const val RESOURCE_ID = "resource-id"
        private const val PLAIN_PASSWORD = "p4ssword"

        private const val PASSKEY_SECRET =
            """{"object_type":"PASSBOLT_SECRET_DATA","resource_type_slug":"v5-passkey","username":"ada@example.com",""" +
                """"passkey":{"rp_id":"example.com","credential_id":"Y3JlZGVudGlhbC1pZC0wMQ","algorithm":-7,""" +
                """"private_key":"MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw"}}"""
    }
}
