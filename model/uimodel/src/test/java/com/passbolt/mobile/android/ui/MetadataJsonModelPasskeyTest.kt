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
import com.google.gson.Gson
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
    fun `passkey accessors read the passkey metadata fields`() {
        val metadata =
            MetadataJsonModel(
                """
                {
                    "object_type": "PASSBOLT_RESOURCE_METADATA",
                    "name": "Example",
                    "username": "ada@example.com",
                    "uris": ["https://login.example.com"],
                    "rp_id": "example.com",
                    "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ",
                    "user_handle": "dXNlci1oYW5kbGU"
                }
                """.trimIndent(),
            )

        assertThat(metadata.name).isEqualTo("Example")
        assertThat(metadata.username).isEqualTo("ada@example.com")
        assertThat(metadata.uris).containsExactly("https://login.example.com")
        assertThat(metadata.rpId).isEqualTo("example.com")
        assertThat(metadata.credentialId).isEqualTo("Y3JlZGVudGlhbC1pZC0wMQ")
        assertThat(metadata.userHandle).isEqualTo("dXNlci1oYW5kbGU")
    }

    @Test
    fun `the relying party id is not derived from the uris`() {
        val metadata = MetadataJsonModel("""{"name": "Example", "uris": ["https://example.com"]}""")

        assertThat(metadata.rpId).isNull()
    }

    @Test
    fun `the passkey fields read as null on a password resource`() {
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

        assertThat(metadata.rpId).isNull()
        assertThat(metadata.credentialId).isNull()
        assertThat(metadata.userHandle).isNull()
    }

    @Test
    fun `passkey accessors write the passkey metadata fields`() {
        val metadata = MetadataJsonModel.empty()

        metadata.rpId = "example.com"
        metadata.credentialId = "Y3JlZGVudGlhbC1pZC0wMQ"
        metadata.userHandle = "dXNlci1oYW5kbGU"

        val reread = MetadataJsonModel(metadata.json)
        assertThat(reread.rpId).isEqualTo("example.com")
        assertThat(reread.credentialId).isEqualTo("Y3JlZGVudGlhbC1pZC0wMQ")
        assertThat(reread.userHandle).isEqualTo("dXNlci1oYW5kbGU")
    }

    @Test
    fun `the prf support flag reads only a json boolean`() {
        assertThat(MetadataJsonModel("""{"name": "Example", "prf_support": true}""").prfSupport).isTrue()
        assertThat(MetadataJsonModel("""{"name": "Example", "prf_support": false}""").prfSupport).isFalse()
        assertThat(MetadataJsonModel("""{"name": "Example", "prf_support": "true"}""").prfSupport).isNull()
        assertThat(MetadataJsonModel("""{"name": "Example"}""").prfSupport).isNull()
    }

    @Test
    fun `the prf support flag is written as a json boolean`() {
        val metadata = MetadataJsonModel.empty()

        metadata.prfSupport = true

        assertThat(MetadataJsonModel(metadata.json).prfSupport).isTrue()
    }
}
