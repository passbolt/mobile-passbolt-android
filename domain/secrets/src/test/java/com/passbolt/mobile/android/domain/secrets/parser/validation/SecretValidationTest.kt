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

package com.passbolt.mobile.android.domain.secrets.parser.validation

import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.passbolt.mobile.android.domain.secrets.parser.mockJSFSchemaRepository
import com.passbolt.mobile.android.domain.secrets.parser.testParserModule
import com.passbolt.mobile.android.jsonmodel.JSON_MODEL_GSON
import com.passbolt.mobile.android.serializers.gson.validation.JsonSchemaValidationRunner
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordAndDescription
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordDescriptionTotp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.Totp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5CustomFields
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5DefaultWithTotp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Note
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5TotpStandalone
import kotlinx.coroutines.test.runTest
import net.jimblackler.jsonschemafriend.SchemaStore
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.qualifier.named
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.stub

@Suppress("LargeClass")
class SecretValidationTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testParserModule)
        }

    private val secretValidationRunner: JsonSchemaValidationRunner by inject()
    private val gson: Gson by inject(named(JSON_MODEL_GSON))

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
            on { schemaForSecret(PasswordDescriptionTotp.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/password-description-totp-secret-schema.json"),
                )
            on { schemaForSecret(V5DefaultWithTotp.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-default-with-totp-secret-schema.json"),
                )
            on { schemaForSecret(Totp.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/totp-secret-schema.json"),
                )
            on { schemaForSecret(V5TotpStandalone.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-totp-standalone-secret-schema.json"),
                )
            on { schemaForSecret(V5CustomFields.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-custom-fields-secret-schema.json"),
                )
            on { schemaForSecret(V5Note.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-note-secret-schema.json"),
                )
            on { schemaForSecret(V5Passkey.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-passkey-secret-schema.json"),
                )
        }
    }

    @Test
    fun `invalid secret for password string resource type should be rejected - v4`() =
        runTest {
            val tooLongPassword =
                (0..PASSWORD_STRING_PASSWORD_MAX_LENGTH + 1)
                    .joinToString { "a" }
            val tooLongPasswordJson = gson.toJson(tooLongPassword)

            val result = secretValidationRunner.isSecretValid(tooLongPasswordJson, PasswordString.slug)

            assertThat(result).isFalse()
        }

    @Test
    fun `invalid secret for password string resource type should be rejected - v5`() =
        runTest {
            val tooLongPassword =
                (0..PASSWORD_STRING_PASSWORD_MAX_LENGTH + 1)
                    .joinToString { "a" }
            val tooLongPasswordJson = gson.toJson(tooLongPassword)

            val result = secretValidationRunner.isSecretValid(tooLongPasswordJson, V5PasswordString.slug)

            assertThat(result).isFalse()
        }

    @Test
    fun `invalid secret for password and description resource type should be rejected - v4`() =
        runTest {
            val tooLongPassword =
                (0..PASSWORD_AND_DESCRIPTION_PASSWORD_MAX_LENGTH + 1)
                    .joinToString { "a" }
            val tooLongDescription =
                (0..PASSWORD_AND_DESCRIPTION_DESCRIPTION_MAX_LENGTH + 1)
                    .joinToString { "a" }

            val invalidSecrets =
                listOf(
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", "desc")
                        addProperty("secret", tooLongPassword)
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", tooLongDescription)
                        addProperty("secret", "pass")
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", tooLongDescription)
                        add("secret", null)
                    },
                ).map { gson.toJson(it) }

            val results =
                invalidSecrets.map {
                    secretValidationRunner.isSecretValid(it, PasswordAndDescription.slug)
                }

            assertThat(results.none { it }).isTrue()
        }

    @Test
    fun `invalid secret for password and description resource type should be rejected - v5`() =
        runTest {
            val tooLongPassword =
                (0..PASSWORD_AND_DESCRIPTION_PASSWORD_MAX_LENGTH + 1)
                    .joinToString { "a" }
            val tooLongDescription =
                (0..PASSWORD_AND_DESCRIPTION_DESCRIPTION_MAX_LENGTH + 1)
                    .joinToString { "a" }

            val invalidSecrets =
                listOf(
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", "desc")
                        addProperty("secret", tooLongPassword)
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", tooLongDescription)
                        addProperty("secret", "pass")
                    },
                ).map { gson.toJson(it) }

            val results = invalidSecrets.map { secretValidationRunner.isSecretValid(it, V5Default.slug) }

            assertThat(results.none { it }).isTrue()
        }

    @Test
    fun `invalid secret for note resource type should be rejected - v5`() =
        runTest {
            val tooLongDescription =
                (0..PASSWORD_AND_DESCRIPTION_DESCRIPTION_MAX_LENGTH + 1)
                    .joinToString { "a" }

            val invalidSecrets =
                listOf(
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", tooLongDescription)
                    },
                ).map { gson.toJson(it) }

            val results = invalidSecrets.map { secretValidationRunner.isSecretValid(it, V5Default.slug) }

            assertThat(results.none { it }).isTrue()
        }

    @Test
    fun `invalid secret for totp resource type should be rejected - v4`() =
        runTest {
            val invalidAlgorithm = "invalid_alg"
            val tooLongKey =
                (0..TOTP_KEY_MAX_LENGTH + 1)
                    .joinToString { "a" }
            val tooFewDigits = TOTP_DIGITS_INCLUSIVE_MIN - 1
            val tooManyDigits = TOTP_DIGITS_INCLUSIVE_MAX + 1

            val invalidSecrets =
                listOf(
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", invalidAlgorithm)
                                addProperty("secret_key", "A")
                                addProperty("digits", 6)
                                addProperty("perdiod", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", tooLongKey)
                                addProperty("digits", 6)
                                addProperty("perdiod", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", "A")
                                addProperty("digits", tooFewDigits)
                                addProperty("perdiod", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", "A")
                                addProperty("digits", tooManyDigits)
                                addProperty("perdiod", 1)
                            },
                        )
                    },
                ).map { gson.toJson(it) }

            val results =
                invalidSecrets.map {
                    secretValidationRunner.isSecretValid(it, Totp.slug)
                }

            assertThat(results.none { it }).isTrue()
        }

    @Test
    fun `invalid secret for totp resource type should be rejected - v5`() =
        runTest {
            val invalidAlgorithm = "invalid_alg"
            val tooLongKey =
                (0..TOTP_KEY_MAX_LENGTH + 1)
                    .joinToString { "a" }
            val tooFewDigits = TOTP_DIGITS_INCLUSIVE_MIN - 1
            val tooManyDigits = TOTP_DIGITS_INCLUSIVE_MAX + 1

            val invalidSecrets =
                listOf(
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", invalidAlgorithm)
                                addProperty("secret_key", "A")
                                addProperty("digits", 6)
                                addProperty("perdiod", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", tooLongKey)
                                addProperty("digits", 6)
                                addProperty("perdiod", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", "A")
                                addProperty("digits", tooFewDigits)
                                addProperty("perdiod", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", "A")
                                addProperty("digits", tooManyDigits)
                                addProperty("perdiod", 1)
                            },
                        )
                    },
                ).map { gson.toJson(it) }

            val results =
                invalidSecrets.map {
                    secretValidationRunner.isSecretValid(it, V5TotpStandalone.slug)
                }

            assertThat(results.none { it }).isTrue()
        }

    @Test
    @Suppress("CyclomaticComplexMethod")
    fun `invalid secret for password description totp resource type should be rejected - v4`() =
        runTest {
            val tooLongPassword =
                (0..PASSWORD_DESCRIPTION_TOTP_PASSWORD_MAX_LENGTH + 1)
                    .joinToString { "a" }
            val tooLongDescription =
                (0..PASSWORD_DESCRIPTION_TOTP_DESCRIPTION_MAX_LENGTH + 1)
                    .joinToString { "a" }
            val invalidAlgorithm = "invalid_alg"
            val tooLongKey =
                (0..PASSWORD_DESCRIPTION_TOTP_TOTP_KEY_MAX_LENGTH + 1)
                    .joinToString { "a" }
            val tooFewDigits =
                PASSWORD_DESCRIPTION_TOTP_TOTP_DIGITS_INCLUSIVE_MIN - 1
            val tooManyDigits =
                PASSWORD_DESCRIPTION_TOTP_TOTP_DIGITS_INCLUSIVE_MAX + 1

            val invalidSecrets =
                listOf(
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("secret", tooLongPassword)
                        addProperty("desc", "desc")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA-256")
                                addProperty("secret_key", "A")
                                addProperty("digits", 6)
                                addProperty("period", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("secret", "pass")
                        addProperty("desc", tooLongDescription)
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA-256")
                                addProperty("secret_key", "A")
                                addProperty("digits", 6)
                                addProperty("period", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("secret", "pass")
                        addProperty("desc", "desc")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", invalidAlgorithm)
                                addProperty("secret_key", "A")
                                addProperty("digits", 6)
                                addProperty("period", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("secret", "pass")
                        addProperty("desc", "desc")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", tooLongKey)
                                addProperty("digits", 6)
                                addProperty("period", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("secret", "pass")
                        addProperty("desc", "desc")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", "a")
                                addProperty("digits", tooFewDigits)
                                addProperty("period", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("secret", "pass")
                        addProperty("desc", "desc")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", "a")
                                addProperty("digits", tooManyDigits)
                                addProperty("period", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        add("secret", null)
                        addProperty("desc", "desc")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA1")
                                addProperty("secret_key", "a")
                                addProperty("digits", tooManyDigits)
                                addProperty("period", 1)
                            },
                        )
                    },
                ).map { gson.toJson(it) }

            val resultsV4 =
                invalidSecrets
                    .map { secretValidationRunner.isSecretValid(it, PasswordDescriptionTotp.slug) }
            val resultsV5 =
                invalidSecrets
                    .map { secretValidationRunner.isSecretValid(it, V5Default.slug) }

            assertThat((resultsV4 + resultsV5).none { it }).isTrue()
        }

    @Test
    fun `valid secret for password string resource type should not be rejected - v4`() =
        runTest {
            val validSecret = gson.toJson("password")

            val result = secretValidationRunner.isSecretValid(validSecret, PasswordString.slug)

            assertThat(result).isTrue()
        }

    @Test
    fun `valid secret for password string resource type should not be rejected - v5`() =
        runTest {
            val validSecret = gson.toJson("password")

            val result = secretValidationRunner.isSecretValid(validSecret, V5PasswordString.slug)

            assertThat(result).isTrue()
        }

    @Test
    fun `valid secret for password and description resource type should not be rejected - v4`() =
        runTest {
            val validSecret =
                JsonObject().apply {
                    addProperty("object_type", "PASSBOLT_SECRET_DATA")
                    addProperty("description", "desc")
                    addProperty("password", "password")
                }
            val validSecretJson = gson.toJson(validSecret)

            val result = secretValidationRunner.isSecretValid(validSecretJson, PasswordAndDescription.slug)

            assertThat(result).isTrue()
        }

    @Test
    fun `valid secret for password and description resource type should not be rejected - v5`() =
        runTest {
            val validSecrets =
                listOf(
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", "desc")
                        addProperty("password", "password")
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", "desc")
                        add("password", null)
                    },
                ).map { gson.toJson(it) }

            val results = validSecrets.map { secretValidationRunner.isSecretValid(it, V5Default.slug) }

            assertThat(results.all { it }).isTrue()
        }

    @Test
    fun `valid secret for note resource type should not be rejected - v5`() =
        runTest {
            val validSecrets =
                listOf(
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", "desc")
                    },
                ).map { gson.toJson(it) }

            val results = validSecrets.map { secretValidationRunner.isSecretValid(it, V5Note.slug) }

            assertThat(results.all { it }).isTrue()
        }

    @Test
    fun `valid secret for totp resource type should be not rejected - v4`() =
        runTest {
            val validSecret =
                JsonObject().apply {
                    addProperty("object_type", "PASSBOLT_SECRET_DATA")
                    add(
                        "totp",
                        JsonObject().apply {
                            addProperty("algorithm", "SHA-1")
                            addProperty("secret_key", "A")
                            addProperty("digits", 6)
                            addProperty("period", 1)
                        },
                    )
                }
            val validSecretJson = gson.toJson(validSecret)

            val result = secretValidationRunner.isSecretValid(validSecretJson, Totp.slug)

            assertThat(result).isTrue()
        }

    @Test
    fun `valid secret for totp resource type should be not rejected - v5`() =
        runTest {
            val validSecret =
                JsonObject().apply {
                    addProperty("object_type", "PASSBOLT_SECRET_DATA")
                    add(
                        "totp",
                        JsonObject().apply {
                            addProperty("algorithm", "SHA-1")
                            addProperty("secret_key", "A")
                            addProperty("digits", 6)
                            addProperty("period", 1)
                        },
                    )
                }
            val validSecretJson = gson.toJson(validSecret)

            val result = secretValidationRunner.isSecretValid(validSecretJson, V5TotpStandalone.slug)

            assertThat(result).isTrue()
        }

    @Test
    fun `valid secret for password description totp resource type should not be rejected - v4`() =
        runTest {
            val validSecret =
                JsonObject().apply {
                    addProperty("object_type", "PASSBOLT_SECRET_DATA")
                    addProperty("description", "desc")
                    addProperty("password", "password")
                    add(
                        "totp",
                        JsonObject().apply {
                            addProperty("algorithm", "SHA-1")
                            addProperty("secret_key", "A")
                            addProperty("digits", 6)
                            addProperty("period", 1)
                        },
                    )
                }
            val validSecretJson = gson.toJson(validSecret)

            val result = secretValidationRunner.isSecretValid(validSecretJson, PasswordDescriptionTotp.slug)

            assertThat(result).isTrue()
        }

    @Test
    fun `valid secret for password description totp resource type should not be rejected - v5`() =
        runTest {
            val validSecrets =
                listOf(
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", "desc")
                        addProperty("password", "password")
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA-1")
                                addProperty("secret_key", "A")
                                addProperty("digits", 6)
                                addProperty("period", 1)
                            },
                        )
                    },
                    JsonObject().apply {
                        addProperty("object_type", "PASSBOLT_SECRET_DATA")
                        addProperty("description", "desc")
                        add("password", null)
                        add(
                            "totp",
                            JsonObject().apply {
                                addProperty("algorithm", "SHA-1")
                                addProperty("secret_key", "A")
                                addProperty("digits", 6)
                                addProperty("period", 1)
                            },
                        )
                    },
                ).map { gson.toJson(it) }

            val results = validSecrets.map { secretValidationRunner.isSecretValid(it, V5DefaultWithTotp.slug) }

            assertThat(results.all { it }).isTrue()
        }

    @Test
    fun `valid secret for v5 custom fields resource type should not be rejected`() =
        runTest {
            val validSecret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "custom_fields": [
                        {
                            "id": "550e8400-e29b-41d4-a716-446655440000",
                            "type": "text",
                            "secret_value": "text value"
                        },
                        {
                            "id": "550e8400-e29b-41d4-a716-446655440001",
                            "type": "password",
                            "secret_value": "secret password"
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

            val result = secretValidationRunner.isSecretValid(validSecret, V5CustomFields.slug)

            assertThat(result).isTrue()
        }

    @Test
    fun `invalid secret for v5 custom fields resource type should be rejected`() =
        runTest {
            val invalidSecrets =
                listOf(
                    """
                    {
                        "object_type": "PASSBOLT_SECRET_DATA",
                        "custom_fields": [
                            {
                                "id": "550e8400-e29b-41d4-a716-446655440000",
                                "type": "invalid_type",
                                "secret_value": "value"
                            }
                        ]
                    }
                    """.trimIndent(),
                    """
                    {
                        "object_type": "PASSBOLT_SECRET_DATA", 
                        "custom_fields": [
                            {
                                "type": "text",
                                "secret_value": "value"
                            }
                        ]
                    }
                    """.trimIndent(),
                )

            val results = invalidSecrets.map { secretValidationRunner.isSecretValid(it, V5CustomFields.slug) }

            assertThat(results.none { it }).isTrue()
        }

    @Test
    @Suppress("CyclomaticComplexMethod")
    fun `invalid secret for passkey resource type should be rejected - v5`() =
        runTest {
            val invalidSecrets =
                listOf(
                    passkeySecret().apply { remove("object_type") },
                    passkeySecret().apply { remove("resource_type_slug") },
                    passkeySecret().apply { remove("username") },
                    passkeySecret().apply { add("username", JsonNull.INSTANCE) },
                    passkeySecret().apply { addProperty("username", 1) },
                    passkeySecret().apply { addProperty("username", "u".repeat(V5_PASSKEY_USER_NAME_MAX_LENGTH + 1)) },
                    passkeySecret().apply { remove("passkey") },
                    passkeySecret().apply { add("passkey", JsonNull.INSTANCE) },
                    passkeySecret().apply { addProperty("passkey", "example.com") },
                    passkeySecret { addProperty("user_display_name", 1) },
                    passkeySecret { addProperty("user_display_name", "d".repeat(V5_PASSKEY_USER_NAME_MAX_LENGTH + 1)) },
                    passkeySecret { remove("rp_id") },
                    passkeySecret { remove("credential_id") },
                    passkeySecret { remove("algorithm") },
                    passkeySecret { remove("private_key") },
                    passkeySecret().apply { addProperty("object_type", "PASSBOLT_RESOURCE_METADATA") },
                    passkeySecret().apply { addProperty("resource_type_slug", "v5-default") },
                    passkeySecret { addProperty("algorithm", "ES256") },
                    passkeySecret { addProperty("algorithm", "-7") },
                    passkeySecret { addProperty("algorithm", V5_PASSKEY_RS256_ALGORITHM) },
                    passkeySecret { addProperty("rp_id", "Example.com") },
                    passkeySecret { addProperty("rp_id", "") },
                    passkeySecret { addProperty("rp_id", "example.com/login") },
                    passkeySecret { addProperty("rp_id", "example.com:8443") },
                    passkeySecret { addProperty("rp_id", "a".repeat(V5_PASSKEY_RP_ID_MAX_LENGTH + 1)) },
                    passkeySecret { addProperty("credential_id", "a".repeat(V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH - 1)) },
                    passkeySecret { addProperty("credential_id", "a".repeat(V5_PASSKEY_CREDENTIAL_ID_MAX_LENGTH + 1)) },
                    passkeySecret { addProperty("credential_id", "Y3JlZGVudGlhbC1pZC0wMQ==") },
                    passkeySecret { addProperty("private_key", "a".repeat(V5_PASSKEY_PRIVATE_KEY_MIN_LENGTH - 1)) },
                    passkeySecret { addProperty("private_key", "a".repeat(V5_PASSKEY_PRIVATE_KEY_MAX_LENGTH + 1)) },
                    passkeySecret { addProperty("private_key", "$V5_PASSKEY_PRIVATE_KEY==") },
                    passkeySecret { add("hmac_credentials", JsonNull.INSTANCE) },
                    passkeySecret { add("hmac_credentials", passkeyHmacCredentials().apply { remove("algorithm") }) },
                    passkeySecret { add("hmac_credentials", passkeyHmacCredentials().apply { remove("cred_with_uv") }) },
                    passkeySecret { add("hmac_credentials", passkeyHmacCredentials().apply { remove("cred_without_uv") }) },
                    passkeySecret {
                        add("hmac_credentials", passkeyHmacCredentials().apply { addProperty("algorithm", "hmac-sha512") })
                    },
                    passkeySecret {
                        add(
                            "hmac_credentials",
                            passkeyHmacCredentials().apply {
                                addProperty("cred_with_uv", "A".repeat(V5_PASSKEY_HMAC_SEED_LENGTH - 1))
                            },
                        )
                    },
                    passkeySecret {
                        add(
                            "hmac_credentials",
                            passkeyHmacCredentials().apply {
                                addProperty("cred_without_uv", "A".repeat(V5_PASSKEY_HMAC_SEED_LENGTH + 1))
                            },
                        )
                    },
                    passkeySecret {
                        add(
                            "hmac_credentials",
                            passkeyHmacCredentials().apply {
                                addProperty("cred_with_uv", "A".repeat(V5_PASSKEY_HMAC_SEED_LENGTH - 1) + "=")
                            },
                        )
                    },
                    passkeySecret {
                        add(
                            "hmac_credentials",
                            passkeyHmacCredentials().apply {
                                addProperty("cred_without_uv", "A".repeat(V5_PASSKEY_HMAC_SEED_LENGTH - 1) + "+")
                            },
                        )
                    },
                ).map { gson.toJson(it) }

            val results = invalidSecrets.map { secretValidationRunner.isSecretValid(it, V5Passkey.slug) }

            assertThat(results.none { it }).isTrue()
        }

    @Test
    fun `valid secret for passkey resource type should not be rejected - v5`() =
        runTest {
            val validSecrets =
                listOf(
                    passkeySecret(),
                    passkeySecret { add("hmac_credentials", passkeyHmacCredentials()) },
                    passkeySecret().apply { addProperty("resource_type_id", "c5f3c2a2-0e1b-4c1a-9e6d-0f1b2c3d4e5f") },
                    passkeySecret().apply { addProperty("username", "") },
                    passkeySecret().apply { addProperty("username", "u".repeat(V5_PASSKEY_USER_NAME_MAX_LENGTH)) },
                    passkeySecret { addProperty("user_display_name", "Ada Lovelace") },
                    passkeySecret { addProperty("user_display_name", "") },
                    passkeySecret { addProperty("user_display_name", "d".repeat(V5_PASSKEY_USER_NAME_MAX_LENGTH)) },
                    passkeySecret { add("user_display_name", JsonNull.INSTANCE) },
                    passkeySecret { addProperty("large_blob", "x") },
                    passkeySecret { addProperty("private_key", "a".repeat(V5_PASSKEY_PRIVATE_KEY_MAX_LENGTH)) },
                    passkeySecret { addProperty("credential_id", "a".repeat(V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH)) },
                    passkeySecret { addProperty("credential_id", "a".repeat(V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH + 1)) },
                    passkeySecret { addProperty("credential_id", "a".repeat(V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH + 2)) },
                    passkeySecret { addProperty("private_key", "a".repeat(V5_PASSKEY_PRIVATE_KEY_MIN_LENGTH + 1)) },
                    passkeySecret { addProperty("private_key", "a".repeat(V5_PASSKEY_PRIVATE_KEY_MIN_LENGTH + 2)) },
                    passkeySecret { addProperty("rp_id", "login.example.com") },
                ).map { gson.toJson(it) }

            val results = validSecrets.map { secretValidationRunner.isSecretValid(it, V5Passkey.slug) }

            assertThat(results.all { it }).isTrue()
        }

    @Test
    fun `passkey secret example of the specification should not be rejected - v5`() =
        runTest {
            val secret =
                """
                {
                    "object_type": "PASSBOLT_SECRET_DATA",
                    "resource_type_slug": "v5-passkey",
                    "username": "alice@example.com",
                    "passkey": {
                        "rp_id": "example.com",
                        "credential_id": "yuDS1TCepE-VXzAgRc2VJw",
                        "algorithm": -7,
                        "private_key": "$V5_PASSKEY_SPECIFICATION_EXAMPLE_PRIVATE_KEY",
                        "user_display_name": "Alice Martin",
                        "hmac_credentials": {
                            "algorithm": "hmac-sha256",
                            "cred_with_uv": "4Kq6Bm8-l_UqCF_YNagyT6J2HxKa5DAGjbBFJbdrlQE",
                            "cred_without_uv": "_xRz7NJyQFi8hVFLoITHvgl2qI_BJOk7YNNfTuhS6wE"
                        }
                    }
                }
                """.trimIndent()

            assertThat(secretValidationRunner.isSecretValid(secret, V5Passkey.slug)).isTrue()
        }

    @Test
    fun `passkey secret with a base64url value of a length that cannot decode should be rejected - v5`() =
        runTest {
            val invalidSecrets =
                listOf(
                    passkeySecret { addProperty("credential_id", "a".repeat(V5_PASSKEY_CREDENTIAL_ID_UNDECODABLE_LENGTH)) },
                    passkeySecret { addProperty("private_key", "a".repeat(V5_PASSKEY_PRIVATE_KEY_UNDECODABLE_LENGTH)) },
                ).map { gson.toJson(it) }

            val results = invalidSecrets.map { secretValidationRunner.isSecretValid(it, V5Passkey.slug) }

            assertThat(results.none { it }).isTrue()
        }

    @Test
    fun `passkey secret with a relying party id that is not a host name should be rejected - v5`() =
        runTest {
            val invalidSecrets =
                listOf(
                    "192.168.0.1",
                    "example.com.",
                    ".example.com",
                    "-example.com",
                    "example-.com",
                    "example.c_m",
                    "example.123",
                    "${"a".repeat(V5_PASSKEY_RP_ID_LABEL_MAX_LENGTH + 1)}.com",
                ).map { rpId -> gson.toJson(passkeySecret { addProperty("rp_id", rpId) }) }

            val results = invalidSecrets.map { secretValidationRunner.isSecretValid(it, V5Passkey.slug) }

            assertThat(results.none { it }).isTrue()
        }

    @Test
    fun `passkey secret with a host name as relying party id should not be rejected - v5`() =
        runTest {
            val validSecrets =
                listOf(
                    "localhost",
                    "a.b",
                    "_dmarc.example.com",
                    "xn--bcher-kva.example",
                    "exa-mple.c0m",
                    "${"a".repeat(V5_PASSKEY_RP_ID_LABEL_MAX_LENGTH)}.com",
                    "${"a".repeat(V5_PASSKEY_RP_ID_LABEL_MAX_LENGTH)}.".repeat(3) + "a".repeat(61),
                ).map { rpId -> gson.toJson(passkeySecret { addProperty("rp_id", rpId) }) }

            val results = validSecrets.map { secretValidationRunner.isSecretValid(it, V5Passkey.slug) }

            assertThat(results.all { it }).isTrue()
        }

    private fun passkeySecret(changePasskeyMembers: JsonObject.() -> Unit = {}) =
        JsonObject().apply {
            addProperty("object_type", "PASSBOLT_SECRET_DATA")
            addProperty("resource_type_slug", "v5-passkey")
            addProperty("username", "ada@example.com")
            add(
                "passkey",
                JsonObject()
                    .apply {
                        addProperty("rp_id", "example.com")
                        addProperty("credential_id", "Y3JlZGVudGlhbC1pZC0wMQ")
                        addProperty("algorithm", V5_PASSKEY_ES256_ALGORITHM)
                        addProperty("private_key", V5_PASSKEY_PRIVATE_KEY)
                    }.apply(changePasskeyMembers),
            )
        }

    private fun passkeyHmacCredentials() =
        JsonObject().apply {
            addProperty("algorithm", "hmac-sha256")
            addProperty("cred_with_uv", "A".repeat(V5_PASSKEY_HMAC_SEED_LENGTH))
            addProperty("cred_without_uv", "B".repeat(V5_PASSKEY_HMAC_SEED_LENGTH))
        }

    private companion object {
        const val PASSWORD_AND_DESCRIPTION_PASSWORD_MIN_LENGTH = 0
        const val PASSWORD_AND_DESCRIPTION_PASSWORD_MAX_LENGTH = 4096
        const val PASSWORD_AND_DESCRIPTION_DESCRIPTION_MIN_LENGTH = 0
        const val PASSWORD_AND_DESCRIPTION_DESCRIPTION_MAX_LENGTH = 10_000

        const val PASSWORD_DESCRIPTION_TOTP_PASSWORD_MIN_LENGTH = 0
        const val PASSWORD_DESCRIPTION_TOTP_PASSWORD_MAX_LENGTH = 4096
        const val PASSWORD_DESCRIPTION_TOTP_DESCRIPTION_MIN_LENGTH = 0
        const val PASSWORD_DESCRIPTION_TOTP_DESCRIPTION_MAX_LENGTH = 10_000
        val PASSWORD_DESCRIPTION_TOTP_TOTP_ALGORITHM_ALLOWED_VALUES = hashSetOf("SHA1", "SHA256", "SHA512")
        const val PASSWORD_DESCRIPTION_TOTP_TOTP_KEY_MIN_LENGTH = 0
        const val PASSWORD_DESCRIPTION_TOTP_TOTP_KEY_MAX_LENGTH = 1024
        const val PASSWORD_DESCRIPTION_TOTP_TOTP_DIGITS_INCLUSIVE_MIN = 6
        const val PASSWORD_DESCRIPTION_TOTP_TOTP_DIGITS_INCLUSIVE_MAX = 8

        const val PASSWORD_STRING_PASSWORD_MIN_LENGTH = 0
        const val PASSWORD_STRING_PASSWORD_MAX_LENGTH = 4096

        val TOTP_ALGORITHM_ALLOWED_VALUES = hashSetOf("SHA1", "SHA256", "SHA512")
        const val TOTP_KEY_MIN_LENGTH = 0
        const val TOTP_KEY_MAX_LENGTH = 1024
        const val TOTP_DIGITS_INCLUSIVE_MIN = 6
        const val TOTP_DIGITS_INCLUSIVE_MAX = 8

        const val V5_CUSTOM_FIELDS_NAME_MAX_LENGTH = 255
        const val V5_CUSTOM_FIELDS_USERNAME_MAX_LENGTH = 255
        const val V5_CUSTOM_FIELDS_DESCRIPTION_MAX_LENGTH = 10_000

        const val V5_PASSKEY_PRIVATE_KEY =
            "MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw"
        const val V5_PASSKEY_SPECIFICATION_EXAMPLE_PRIVATE_KEY =
            "MIGHAgEAMBMGByqGSM49AgEGCCqGSM49AwEHBG0wawIBAQQguHI-5zZwXwevH0ygppdhTAlk2cjtLF" +
                "2zE9iRjEyvGaChRANCAAS4os8mjfeCHpB4oL_F6b8lnsXVAiM1BhAm2ZszurCdU01PVaKuCZlUzguei" +
                "Ik6bDLl60K03ykfhnHfcqiwSWsz"
        const val V5_PASSKEY_USER_NAME_MAX_LENGTH = 255
        const val V5_PASSKEY_PRIVATE_KEY_MIN_LENGTH = 90
        const val V5_PASSKEY_PRIVATE_KEY_MAX_LENGTH = 256
        const val V5_PASSKEY_RP_ID_MAX_LENGTH = 253
        const val V5_PASSKEY_RP_ID_LABEL_MAX_LENGTH = 63
        const val V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH = 22
        const val V5_PASSKEY_CREDENTIAL_ID_MAX_LENGTH = 1364
        const val V5_PASSKEY_CREDENTIAL_ID_UNDECODABLE_LENGTH = 25
        const val V5_PASSKEY_PRIVATE_KEY_UNDECODABLE_LENGTH = 93
        const val V5_PASSKEY_HMAC_SEED_LENGTH = 43
        const val V5_PASSKEY_ES256_ALGORITHM = -7
        const val V5_PASSKEY_RS256_ALGORITHM = -257
    }
}
