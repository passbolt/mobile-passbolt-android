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

package com.passbolt.mobile.android.domain.secrets.parser

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordAndDescription
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PasswordString
import com.passbolt.mobile.android.ui.DecryptedSecretOrError.DecryptedSecret
import com.passbolt.mobile.android.ui.DecryptedSecretOrError.Error.ValidationError
import kotlinx.coroutines.test.runTest
import net.jimblackler.jsonschemafriend.SchemaStore
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.stub

class SecretParserTypeMarkerTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testParserModule)
        }

    private val secretParser: SecretParser by inject()

    @Before
    fun setup() {
        mockJSFSchemaRepository.stub {
            on { schemaForSecret(PasswordString.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/password-string-secret-schema.json"),
                )
            on { schemaForSecret(V5PasswordString.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-password-string-secret-schema.json"),
                )
            on { schemaForSecret(PasswordAndDescription.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/password-and-description-secret-schema.json"),
                )
            on { schemaForSecret(V5Default.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-default-secret-schema.json"),
                )
            on { schemaForSecret(V5Passkey.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-passkey-secret-schema.json"),
                )
        }
    }

    @Test
    fun `passkey secret should be refused for v4 password string resource type`() =
        runTest {
            val secretResult = secretParser.parseSecret(PasswordString.slug, PASSKEY_SECRET)

            assertThat(secretResult).isInstanceOf(ValidationError::class.java)
        }

    @Test
    fun `passkey secret should be refused for v5 password string resource type`() =
        runTest {
            val secretResult = secretParser.parseSecret(V5PasswordString.slug, PASSKEY_SECRET)

            assertThat(secretResult).isInstanceOf(ValidationError::class.java)
        }

    @Test
    fun `passkey secret written on one line should be refused for password string resource types`() =
        runTest {
            val v4SecretResult = secretParser.parseSecret(PasswordString.slug, PASSKEY_SECRET_ON_ONE_LINE)
            val v5SecretResult = secretParser.parseSecret(V5PasswordString.slug, PASSKEY_SECRET_ON_ONE_LINE)

            assertThat(v4SecretResult).isInstanceOf(ValidationError::class.java)
            assertThat(v5SecretResult).isInstanceOf(ValidationError::class.java)
        }

    @Test
    fun `plain password should parse for password string resource types`() =
        runTest {
            val v4SecretResult = secretParser.parseSecret(PasswordString.slug, PLAIN_PASSWORD)
            val v5SecretResult = secretParser.parseSecret(V5PasswordString.slug, PLAIN_PASSWORD)

            assertThat((v4SecretResult as DecryptedSecret).secret.password).isEqualTo(PLAIN_PASSWORD)
            assertThat((v5SecretResult as DecryptedSecret).secret.password).isEqualTo(PLAIN_PASSWORD)
        }

    @Test
    fun `password that is a json object without the type marker should parse for password string resource types`() =
        runTest {
            val password = """{"client_id":"mobile","client_secret":"s3cret"}"""

            val v4SecretResult = secretParser.parseSecret(PasswordString.slug, password)
            val v5SecretResult = secretParser.parseSecret(V5PasswordString.slug, password)

            assertThat((v4SecretResult as DecryptedSecret).secret.password).isEqualTo(password)
            assertThat((v5SecretResult as DecryptedSecret).secret.password).isEqualTo(password)
        }

    @Test
    fun `password that is a json object marked for a type other than passkey should parse for password string resource type`() =
        runTest {
            val password = """{"resource_type_slug":"v5-default","password":"p4ssword"}"""

            val secretResult = secretParser.parseSecret(V5PasswordString.slug, password)

            assertThat((secretResult as DecryptedSecret).secret.password).isEqualTo(password)
        }

    @Test
    fun `password that is a json object with a type marker that is not a string should parse for password string resource type`() =
        runTest {
            val password = """{"resource_type_slug":null}"""

            val secretResult = secretParser.parseSecret(V5PasswordString.slug, password)

            assertThat((secretResult as DecryptedSecret).secret.password).isEqualTo(password)
        }

    @Test
    fun `password that is a json array holding the passkey marker should parse for password string resource type`() =
        runTest {
            val password = """[{"resource_type_slug":"v5-passkey"}]"""

            val secretResult = secretParser.parseSecret(V5PasswordString.slug, password)

            assertThat((secretResult as DecryptedSecret).secret.password).isEqualTo(password)
        }

    @Test
    fun `password that is unfinished json should parse for password string resource type`() =
        runTest {
            val password = """{"resource_type_slug":"v5-passkey""""

            val secretResult = secretParser.parseSecret(V5PasswordString.slug, password)

            assertThat((secretResult as DecryptedSecret).secret.password).isEqualTo(password)
        }

    @Test
    fun `secret marked as passkey should be refused for v5 default resource type`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": "v5-passkey",
                    "password": "p4ssword"
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5Default.slug, secret)

            assertThat(secretResult).isInstanceOf(ValidationError::class.java)
        }

    @Test
    fun `secret marked for another resource type should be refused for v5 default resource type`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": "v5-default-with-totp",
                    "password": "p4ssword"
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5Default.slug, secret)

            assertThat(secretResult).isInstanceOf(ValidationError::class.java)
        }

    @Test
    fun `secret with a type marker that is not a string should be refused for v5 default resource type`() =
        runTest {
            val secretWithNullMarker =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": null,
                    "password": "p4ssword"
                }
                """.trimIndent()
            val secretWithNumberMarker =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": 7,
                    "password": "p4ssword"
                }
                """.trimIndent()

            val nullMarkerResult = secretParser.parseSecret(V5Default.slug, secretWithNullMarker)
            val numberMarkerResult = secretParser.parseSecret(V5Default.slug, secretWithNumberMarker)

            assertThat(nullMarkerResult).isInstanceOf(ValidationError::class.java)
            assertThat(numberMarkerResult).isInstanceOf(ValidationError::class.java)
        }

    @Test
    fun `secret marked for its own resource type should parse for v5 default resource type`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": "v5-default",
                    "password": "p4ssword"
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5Default.slug, secret)

            assertThat((secretResult as DecryptedSecret).secret.secret).isEqualTo("p4ssword")
        }

    @Test
    fun `secret without the type marker should parse for v5 default resource type`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "password": "p4ssword"
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5Default.slug, secret)

            assertThat((secretResult as DecryptedSecret).secret.secret).isEqualTo("p4ssword")
        }

    @Test
    fun `secret marked as passkey should be refused for v4 password and description resource type`() =
        runTest {
            val secret =
                """
                {
                    "resource_type_slug": "v5-passkey",
                    "password": "p4ssword",
                    "description": "note"
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(PasswordAndDescription.slug, secret)

            assertThat(secretResult).isInstanceOf(ValidationError::class.java)
        }

    @Test
    fun `secret marked for another resource type should be refused for v5 passkey resource type`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": "v5-default",
                    "username": "ada@example.com",
                    "passkey": {
                        "rp_id": "example.com",
                        "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ",
                        "algorithm": -7,
                        "private_key": "MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw"
                    }
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5Passkey.slug, secret)

            assertThat(secretResult).isInstanceOf(ValidationError::class.java)
        }

    @Test
    fun `passkey secret should parse for v5 passkey resource type`() =
        runTest {
            val secretResult = secretParser.parseSecret(V5Passkey.slug, PASSKEY_SECRET)

            assertThat((secretResult as DecryptedSecret).secret.json).isEqualTo(PASSKEY_SECRET)
        }

    private companion object {
        const val PLAIN_PASSWORD = "\\\"!@#_$%^&*()"

        val PASSKEY_SECRET =
            """
            {
                "object_type": "PASSBOLT_SECRET_DATA",
                "resource_type_slug": "v5-passkey",
                "username": "ada@example.com",
                "passkey": {
                    "rp_id": "example.com",
                    "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ",
                    "algorithm": -7,
                    "private_key": "MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw",
                    "hmac_credentials": {
                        "algorithm": "hmac-sha256",
                        "cred_with_uv": "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
                        "cred_without_uv": "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
                    }
                }
            }
            """.trimIndent()

        const val PASSKEY_SECRET_ON_ONE_LINE =
            """{"object_type":"PASSBOLT_SECRET_DATA","resource_type_slug":"v5-passkey","username":"ada@example.com",""" +
                """"passkey":{"rp_id":"example.com","credential_id":"Y3JlZGVudGlhbC1pZC0wMQ","algorithm":-7,""" +
                """"private_key":"MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw"}}"""
    }
}
