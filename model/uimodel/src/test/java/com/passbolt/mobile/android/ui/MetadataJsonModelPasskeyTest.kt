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

package com.passbolt.mobile.android.ui

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.google.gson.Gson
import com.google.gson.JsonParser
import com.jayway.jsonpath.Configuration
import com.jayway.jsonpath.Option
import com.jayway.jsonpath.spi.json.GsonJsonProvider
import com.jayway.jsonpath.spi.mapper.GsonMappingProvider
import com.passbolt.mobile.android.jsonmodel.JSON_MODEL_GSON
import com.passbolt.mobile.android.jsonmodel.jsonpathops.JsonPathJsonPathOps
import com.passbolt.mobile.android.jsonmodel.jsonpathops.JsonPathsOps
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import java.util.EnumSet

class MetadataJsonModelPasskeyTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                module {
                    single(named(JSON_MODEL_GSON)) { Gson() }
                    singleOf(::JsonPathJsonPathOps) bind JsonPathsOps::class
                    single {
                        Configuration
                            .builder()
                            .jsonProvider(GsonJsonProvider())
                            .mappingProvider(GsonMappingProvider())
                            .options(EnumSet.noneOf(Option::class.java))
                            .build()
                    }
                },
            )
        }

    @Test
    fun `the passkey accessor reads the passkey member of the specification example`() {
        val metadata =
            MetadataJsonModel(
                """
                {
                    "object_type": "PASSBOLT_RESOURCE_METADATA",
                    "resource_type_id": "c7a0a0f4-6f6b-5b4e-9f0d-3a1e2b9c4d50",
                    "name": "example.com",
                    "username": "alice@example.com",
                    "passkey": {
                        "rp_id": "example.com",
                        "credential_id": "yuDS1TCepE-VXzAgRc2VJw",
                        "user_handle": "tgxcV0RS0EwaVt_lsRJB63GS0tUJcLPeJz5o2rlkG8M",
                        "prf_support": true
                    },
                    "uris": ["https://login.example.com"]
                }
                """.trimIndent(),
            )

        assertThat(metadata.name).isEqualTo("example.com")
        assertThat(metadata.username).isEqualTo("alice@example.com")
        assertThat(metadata.uris).containsExactly("https://login.example.com")
        assertThat(metadata.passkey)
            .isEqualTo(
                MetadataPasskeyModel(
                    rpId = "example.com",
                    credentialId = "yuDS1TCepE-VXzAgRc2VJw",
                    userHandle = "tgxcV0RS0EwaVt_lsRJB63GS0tUJcLPeJz5o2rlkG8M",
                    prfSupport = true,
                ),
            )
    }

    @Test
    fun `the passkey member is not derived from the uris`() {
        val metadata = MetadataJsonModel("""{"name": "Example", "uris": ["https://example.com"]}""")

        assertThat(metadata.passkey).isNull()
    }

    @Test
    fun `the passkey member reads as null on a password resource`() {
        val metadata =
            MetadataJsonModel(
                """
                {
                    "name": "name",
                    "username": "username",
                    "uris": ["https://passbolt.com"]
                }
                """.trimIndent(),
            )

        assertThat(metadata.passkey).isNull()
    }

    @Test
    fun `a passkey member that is null or not an object reads as null`() {
        listOf("null", "\"example.com\"", "1", "true", "[]").forEach { passkey ->
            val metadata = MetadataJsonModel("""{"name": "Example", "passkey": $passkey}""")

            assertWithMessage(passkey).that(metadata.passkey).isNull()
        }
    }

    @Test
    fun `a passkey member holding a member of the wrong type reads as null`() {
        listOf(
            """{"rp_id": {}, "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ", "user_handle": "dXNlci1oYW5kbGU", "prf_support": true}""",
            """{"rp_id": "example.com", "credential_id": [], "user_handle": "dXNlci1oYW5kbGU", "prf_support": true}""",
            """{"rp_id": "example.com", "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ", "user_handle": {}, "prf_support": true}""",
            """{"rp_id": "example.com", "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ", "user_handle": "dXNlci1oYW5kbGU", "prf_support": {}}""",
        ).forEach { passkey ->
            val metadata = MetadataJsonModel("""{"name": "Example", "passkey": $passkey}""")

            assertWithMessage(passkey).that(metadata.passkey).isNull()
        }
    }

    @Test
    fun `members missing from the passkey member read as null`() {
        val metadata = MetadataJsonModel("""{"name": "Example", "passkey": {}}""")

        assertThat(metadata.passkey).isEqualTo(MetadataPasskeyModel(rpId = null, credentialId = null, userHandle = null, prfSupport = null))
    }

    @Test
    fun `the prf support flag is read as stored`() {
        assertThat(MetadataJsonModel("""{"name": "Example", "passkey": {"prf_support": true}}""").passkey?.prfSupport).isTrue()
        assertThat(MetadataJsonModel("""{"name": "Example", "passkey": {"prf_support": false}}""").passkey?.prfSupport).isFalse()
    }

    @Test
    fun `the passkey accessor writes the passkey member as one object with a json boolean`() {
        val metadata = MetadataJsonModel.empty()

        metadata.passkey =
            MetadataPasskeyModel(
                rpId = "example.com",
                credentialId = "Y3JlZGVudGlhbC1pZC0wMQ",
                userHandle = "dXNlci1oYW5kbGU",
                prfSupport = true,
            )

        val expected =
            """
            {
                "name": "",
                "passkey": {
                    "rp_id": "example.com",
                    "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ",
                    "user_handle": "dXNlci1oYW5kbGU",
                    "prf_support": true
                }
            }
            """.trimIndent()
        assertThat(JsonParser.parseString(metadata.json)).isEqualTo(JsonParser.parseString(expected))
    }

    @Test
    fun `writing the passkey member replaces the stored one`() {
        val metadata = MetadataJsonModel("""{"name": "Example", "passkey": {"rp_id": "old.example.com", "prf_support": false}}""")

        metadata.passkey =
            MetadataPasskeyModel(
                rpId = "example.com",
                credentialId = "Y3JlZGVudGlhbC1pZC0wMQ",
                userHandle = "dXNlci1oYW5kbGU",
                prfSupport = true,
            )

        assertThat(MetadataJsonModel(metadata.json).passkey?.rpId).isEqualTo("example.com")
        assertThat(MetadataJsonModel(metadata.json).passkey?.prfSupport).isTrue()
    }

    @Test
    fun `writing null removes the passkey member`() {
        val metadata = MetadataJsonModel("""{"name": "Example", "passkey": {"rp_id": "example.com"}}""")

        metadata.passkey = null

        assertThat(JsonParser.parseString(metadata.json).asJsonObject.has("passkey")).isFalse()
    }
}
