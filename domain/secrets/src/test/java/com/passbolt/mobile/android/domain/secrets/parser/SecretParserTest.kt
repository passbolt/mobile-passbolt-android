/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2021 Passbolt SA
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
import com.passbolt.mobile.android.jsonmodel.delegates.SecretCustomFieldType.BOOLEAN
import com.passbolt.mobile.android.jsonmodel.delegates.SecretCustomFieldType.NUMBER
import com.passbolt.mobile.android.jsonmodel.delegates.SecretCustomFieldType.PASSWORD
import com.passbolt.mobile.android.jsonmodel.delegates.SecretCustomFieldType.TEXT
import com.passbolt.mobile.android.jsonmodel.delegates.SecretCustomFieldType.URI
import com.passbolt.mobile.android.supportedresourceTypes.ContentType
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordAndDescription
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.Totp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5CustomFields
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Note
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PinCodeStandalone
import com.passbolt.mobile.android.ui.DecryptedSecretOrError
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

class SecretParserTest : KoinTest {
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
            on { schemaForSecret(PasswordAndDescription.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/password-and-description-secret-schema.json"),
                )
            on { schemaForSecret(ContentType.PasswordDescriptionTotp.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/password-description-totp-secret-schema.json"),
                )
            on { schemaForSecret(Totp.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/totp-secret-schema.json"),
                )
            on { schemaForSecret(V5CustomFields.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-custom-fields-secret-schema.json"),
                )
            on { schemaForSecret(V5Note.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-note-secret-schema.json"),
                )
            on { schemaForSecret(V5PinCodeStandalone.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-pin-code-secret-schema.json"),
                )
            on { schemaForSecret(V5Passkey.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-passkey-secret-schema.json"),
                )
        }
    }

    @Test
    fun `password should parse correct for password string secret`() =
        runTest {
            val secret = "\\\"!@#_$%^&*()"

            val secretResult = secretParser.parseSecret(PasswordString.slug, secret)

            assertThat(secretResult).isInstanceOf(DecryptedSecretOrError.DecryptedSecret::class.java)
            assertThat((secretResult as DecryptedSecretOrError.DecryptedSecret).secret.password).isEqualTo(secret)
        }

    @Test
    fun `password and description should parse correct for password description secret`() =
        runTest {
            val secret =
                """
                {
                    "password": "\"!@#_$%^&*()",
                    "description": "desc"
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(PasswordAndDescription.slug, secret)

            assertThat(secretResult).isInstanceOf(DecryptedSecretOrError.DecryptedSecret::class.java)
            val parsedSecret = (secretResult as DecryptedSecretOrError.DecryptedSecret).secret
            assertThat(parsedSecret.secret).isEqualTo("\"!@#_\$%^&*()")
            assertThat(parsedSecret.description).isEqualTo("desc")
        }

    @Test
    fun `totp should parse correct for standalone totp secret`() =
        runTest {
            val secret =
                """
                {
                    "totp": {
                        "digits": 6,
                        "period": 30,
                        "algorithm": "SHA256",
                        "secret_key": "secret"
                    }
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(Totp.slug, secret)

            assertThat(secretResult).isInstanceOf(DecryptedSecretOrError.DecryptedSecret::class.java)
            val parsedSecret = (secretResult as DecryptedSecretOrError.DecryptedSecret).secret
            assertThat(parsedSecret.totp?.digits).isEqualTo(6)
            assertThat(parsedSecret.totp?.period).isEqualTo(30)
            assertThat(parsedSecret.totp?.algorithm).isEqualTo("SHA256")
            assertThat(parsedSecret.totp?.key).isEqualTo("secret")
        }

    @Test
    fun `password description and totp should parse correct for password description totp secret`() =
        runTest {
            val secret =
                """
                {
                    "password": "pass",
                    "description": "desc",
                    "totp": {
                        "digits": 6,
                        "period": 30,
                        "algorithm": "SHA256",
                        "secret_key": "secret"
                    }
                }
                """.trimIndent()

            val parsedSecretResult = secretParser.parseSecret(PasswordAndDescription.slug, secret)

            assertThat(parsedSecretResult).isInstanceOf(DecryptedSecretOrError.DecryptedSecret::class.java)
            val parsedSecret = (parsedSecretResult as DecryptedSecretOrError.DecryptedSecret).secret
            assertThat(parsedSecret.secret).isEqualTo("pass")
            assertThat(parsedSecret.description).isEqualTo("desc")
            assertThat(parsedSecret.totp?.digits).isEqualTo(6)
            assertThat(parsedSecret.totp?.period).isEqualTo(30)
            assertThat(parsedSecret.totp?.algorithm).isEqualTo("SHA256")
            assertThat(parsedSecret.totp?.key).isEqualTo("secret")
        }

    @Test
    fun `custom fields should parse correct for v5 custom fields secret`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "custom_fields": [
                        {
                            "id": "550e8400-e29b-41d4-a716-446655440000",
                            "type": "text",
                            "secret_value": "value1"
                        },
                        {
                            "id": "550e8400-e29b-41d4-a716-446655440001",
                            "type": "password",
                            "secret_value": "value2"
                        },
                        {
                            "id": "550e8400-e29b-41d4-a716-446655440002",
                            "type": "boolean",
                            "secret_value": true
                        },
                        {
                            "id": "550e8400-e29b-41d4-a716-446655440003",
                            "type": "number",
                            "secret_value": 8080
                        },
                        {
                            "id": "550e8400-e29b-41d4-a716-446655440004",
                            "type": "uri",
                            "secret_value": "https://passbolt.com"
                        }
                    ]
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5CustomFields.slug, secret)
            assertThat(secretResult).isInstanceOf(DecryptedSecretOrError.DecryptedSecret::class.java)
            val parsedSecret = (secretResult as DecryptedSecretOrError.DecryptedSecret).secret

            assertThat(parsedSecret.customFields).hasSize(5)

            val customFields = parsedSecret.customFields!!
            assertThat(customFields[0].type).isEqualTo(TEXT)
            assertThat(customFields[0].secretValue?.asString).isEqualTo("value1")

            assertThat(customFields[1].type).isEqualTo(PASSWORD)
            assertThat(customFields[1].secretValue?.asString).isEqualTo("value2")

            assertThat(customFields[2].type).isEqualTo(BOOLEAN)
            assertThat(customFields[2].secretValue?.asBoolean).isEqualTo(true)

            assertThat(customFields[3].type).isEqualTo(NUMBER)
            assertThat(customFields[3].secretValue?.asInt).isEqualTo(8080)

            assertThat(customFields[4].type).isEqualTo(URI)
            assertThat(customFields[4].secretValue?.asString).isEqualTo("https://passbolt.com")
        }

    @Test
    fun `note should parse correct for description secret`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "description": "desc"
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5Note.slug, secret)

            assertThat(secretResult).isInstanceOf(DecryptedSecretOrError.DecryptedSecret::class.java)
            val parsedSecret = (secretResult as DecryptedSecretOrError.DecryptedSecret).secret
            assertThat(parsedSecret.description).isEqualTo("desc")
        }

    @Test
    fun `pin code should parse correct for v5 pin code secret`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "pin_code": "12345",
                    "description": "desc"
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5PinCodeStandalone.slug, secret)

            assertThat(secretResult).isInstanceOf(DecryptedSecretOrError.DecryptedSecret::class.java)
            val parsedSecret = (secretResult as DecryptedSecretOrError.DecryptedSecret).secret
            assertThat(parsedSecret.pinCode).isEqualTo("12345")
            assertThat(parsedSecret.description).isEqualTo("desc")
        }

    @Test
    fun `passkey should parse correct for v5 passkey secret`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": "v5-passkey",
                    "username": "ada@example.com",
                    "passkey": {
                        "rp_id": "example.com",
                        "credential_id": "$PASSKEY_CREDENTIAL_ID",
                        "algorithm": -7,
                        "private_key": "$PASSKEY_PRIVATE_KEY",
                        "user_display_name": "Ada Lovelace",
                        "hmac_credentials": {
                            "algorithm": "hmac-sha256",
                            "cred_with_uv": "$PASSKEY_HMAC_SEED",
                            "cred_without_uv": "$PASSKEY_HMAC_SEED"
                        }
                    }
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5Passkey.slug, secret)

            assertThat(secretResult).isInstanceOf(DecryptedSecretOrError.DecryptedSecret::class.java)
            val parsedSecret = (secretResult as DecryptedSecretOrError.DecryptedSecret).secret
            assertThat(parsedSecret.passkey?.privateKey).isEqualTo(PASSKEY_PRIVATE_KEY)
            assertThat(parsedSecret.passkey?.rpId).isEqualTo("example.com")
            assertThat(parsedSecret.passkey?.credentialId).isEqualTo(PASSKEY_CREDENTIAL_ID)
            assertThat(parsedSecret.json).isEqualTo(secret)
        }

    @Test
    fun `passkey without hmac credentials should parse`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": "v5-passkey",
                    "username": "",
                    "passkey": {
                        "rp_id": "example.com",
                        "credential_id": "$PASSKEY_CREDENTIAL_ID",
                        "algorithm": -7,
                        "private_key": "$PASSKEY_PRIVATE_KEY"
                    }
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5Passkey.slug, secret)

            assertThat(secretResult).isInstanceOf(DecryptedSecretOrError.DecryptedSecret::class.java)
            val parsedSecret = (secretResult as DecryptedSecretOrError.DecryptedSecret).secret
            assertThat(parsedSecret.passkey?.privateKey).isEqualTo(PASSKEY_PRIVATE_KEY)
        }

    @Test
    fun `passkey secret without the passkey member should not parse`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": "v5-passkey",
                    "username": "ada@example.com"
                }
                """.trimIndent()

            val secretResult = secretParser.parseSecret(V5Passkey.slug, secret)

            assertThat(secretResult).isInstanceOf(DecryptedSecretOrError.Error.ValidationError::class.java)
        }

    private companion object {
        const val PASSKEY_PRIVATE_KEY =
            "MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw"
        const val PASSKEY_CREDENTIAL_ID = "Y3JlZGVudGlhbC1pZC0wMQ"
        const val PASSKEY_HMAC_SEED = "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA"
    }
}
