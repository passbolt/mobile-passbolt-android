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

package com.passbolt.mobile.android.core.webauthn

import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.google.gson.JsonArray
import com.google.gson.JsonNull
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.google.gson.JsonPrimitive
import com.passbolt.mobile.android.core.webauthn.ParseResult.Malformed
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.TestVectors.CREDENTIAL_ID_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.CRED_WITHOUT_UV_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.CRED_WITH_UV_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_PKCS8_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.RP_ID
import com.passbolt.mobile.android.core.webauthn.TestVectors.USER_NAME
import com.passbolt.mobile.android.core.webauthn.TestVectors.hmacCredentialsJson
import com.passbolt.mobile.android.core.webauthn.TestVectors.passkeySecretJson
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject

class PasskeySecretParserTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val parser: PasskeySecretParser by inject()

    @Test
    fun `a complete secret is parsed with the credential id normalised to unpadded base64url`() {
        val secret =
            parsed(
                passkeySecretJson(
                    credentialId = "$CREDENTIAL_ID_BASE64URL=",
                    hmacCredentials = hmacCredentialsJson(),
                ),
            )

        assertThat(secret.username).isEqualTo(USER_NAME)
        assertThat(secret.rpId).isEqualTo(RP_ID)
        assertThat(secret.credentialId).isEqualTo(CREDENTIAL_ID_BASE64URL)
        assertThat(secret.algorithm).isEqualTo(-7)
        assertThat(secret.privateKey).isEqualTo(RFC8152_PKCS8_BASE64URL)
        assertThat(secret.hmacCredentials!!.algorithm).isEqualTo("hmac-sha256")
        assertThat(secret.hmacCredentials!!.credWithUv).isEqualTo(CRED_WITH_UV_BASE64URL)
        assertThat(secret.hmacCredentials!!.credWithoutUv).isEqualTo(CRED_WITHOUT_UV_BASE64URL)
    }

    @Test
    fun `a secret without hmac credentials parses with none`() {
        assertThat(parsed(passkeySecretJson()).hmacCredentials).isNull()
    }

    @Test
    fun `hmac credentials given as null are malformed`() {
        val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
        secret["passkey"].asJsonObject.add("hmac_credentials", JsonNull.INSTANCE)

        assertThat(parser.parse(secret.toString())).isEqualTo(Malformed)
    }

    @Test
    fun `a passkey member that is not an object is malformed`() {
        listOf(JsonNull.INSTANCE, JsonPrimitive("x"), JsonPrimitive(1), JsonArray()).forEach { passkey ->
            val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
            secret.add("passkey", passkey)

            assertWithMessage(passkey.toString()).that(parser.parse(secret.toString())).isEqualTo(Malformed)
        }
    }

    @Test
    fun `an empty user name is parsed as an empty one`() {
        assertThat(parsed(passkeySecretJson(username = "")).username).isEmpty()
    }

    @Test
    fun `a user name given as null is malformed`() {
        val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
        secret.add("username", JsonNull.INSTANCE)

        assertThat(parser.parse(secret.toString())).isEqualTo(Malformed)
    }

    @Test
    fun `a user display name given as a string or as null is accepted`() {
        listOf(JsonPrimitive("Ada Lovelace"), JsonPrimitive(""), JsonNull.INSTANCE).forEach { displayName ->
            val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
            secret["passkey"].asJsonObject.add("user_display_name", displayName)

            assertWithMessage(displayName.toString()).that(parser.parse(secret.toString())).isInstanceOf(Parsed::class.java)
        }
    }

    @Test
    fun `hmac credentials missing a member are malformed`() {
        listOf("algorithm", "cred_with_uv", "cred_without_uv").forEach { member ->
            val hmacCredentials = hmacCredentialsJson().apply { remove(member) }

            assertWithMessage(member).that(parser.parse(passkeySecretJson(hmacCredentials = hmacCredentials))).isEqualTo(Malformed)
        }
    }

    @Test
    fun `members the client does not know are ignored`() {
        val secret = JsonParser.parseString(passkeySecretJson(hmacCredentials = hmacCredentialsJson())).asJsonObject
        val passkey = secret["passkey"].asJsonObject
        secret.addProperty("resource_type_id", "resource-type-id")
        passkey.addProperty("large_blob", "x")
        passkey.add("cred_blob", JsonObject())
        passkey["hmac_credentials"].asJsonObject.addProperty("cred_with_pin", "x")

        val passkeySecret = parsed(secret.toString())

        assertThat(passkeySecret.rpId).isEqualTo(RP_ID)
        assertThat(passkeySecret.credentialId).isEqualTo(CREDENTIAL_ID_BASE64URL)
        assertThat(passkeySecret.hmacCredentials!!.credWithUv).isEqualTo(CRED_WITH_UV_BASE64URL)
    }

    @Test
    fun `a parsed secret does not print its contents`() {
        val secret = parsed(passkeySecretJson(hmacCredentials = hmacCredentialsJson()))

        assertThat(secret.toString()).doesNotContain(RFC8152_PKCS8_BASE64URL)
        assertThat(secret.hmacCredentials.toString()).doesNotContain(CRED_WITH_UV_BASE64URL)
    }

    @Test
    fun `a missing required member is malformed`() {
        REQUIRED_MEMBERS.forEach { member ->
            val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
            secret.remove(member)

            assertWithMessage(member).that(parser.parse(secret.toString())).isEqualTo(Malformed)
        }
        REQUIRED_PASSKEY_MEMBERS.forEach { member ->
            val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
            secret["passkey"].asJsonObject.remove(member)

            assertWithMessage(member).that(parser.parse(secret.toString())).isEqualTo(Malformed)
        }
    }

    @Test
    fun `a member of the wrong type is malformed`() {
        REQUIRED_MEMBERS.forEach { member ->
            val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
            secret.addProperty(member, 1)

            assertWithMessage(member).that(parser.parse(secret.toString())).isEqualTo(Malformed)
        }
        val passkeyMembers = REQUIRED_PASSKEY_MEMBERS - "algorithm" + "user_display_name" + "hmac_credentials"
        passkeyMembers.forEach { member ->
            val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
            secret["passkey"].asJsonObject.addProperty(member, 1)

            assertWithMessage(member).that(parser.parse(secret.toString())).isEqualTo(Malformed)
        }
    }

    @Test
    fun `an algorithm that is not a whole JSON number is malformed`() {
        val notNumbers =
            listOf<(JsonObject) -> Unit>(
                { it.addProperty("algorithm", "ES256") },
                { it.addProperty("algorithm", "-7") },
                { it.addProperty("algorithm", true) },
                { it.addProperty("algorithm", -7.5) },
                { it.add("algorithm", JsonNull.INSTANCE) },
            )

        notNumbers.forEachIndexed { index, replaceAlgorithm ->
            val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
            replaceAlgorithm(secret["passkey"].asJsonObject)

            assertWithMessage(index.toString()).that(parser.parse(secret.toString())).isEqualTo(Malformed)
        }
    }

    @Test
    fun `a wrong object type is malformed`() {
        assertThat(parser.parse(passkeySecretJson(objectType = "PASSBOLT_RESOURCE_METADATA"))).isEqualTo(Malformed)
    }

    @Test
    fun `a resource type slug other than the passkey one is malformed`() {
        listOf("v5-default", "V5-PASSKEY", "").forEach { slug ->
            assertWithMessage(slug).that(parser.parse(passkeySecretJson(resourceTypeSlug = slug))).isEqualTo(Malformed)
        }
    }

    @Test
    fun `a credential id that is not 1 to 1023 bytes of base64url is malformed`() {
        listOf("***", "", ByteArray(1024).toBase64Url()).forEach { credentialId ->
            assertWithMessage(credentialId).that(parser.parse(passkeySecretJson(credentialId = credentialId))).isEqualTo(Malformed)
        }
    }

    @Test
    fun `anything but a strict JSON object is malformed`() {
        val notObjects =
            listOf(
                "",
                "secret",
                "[]",
                "null",
                "\"$RFC8152_PKCS8_BASE64URL\"",
                "{rp_id:'example.com'}",
                passkeySecretJson() + " trailing",
            )

        notObjects.forEach { json ->
            assertWithMessage(json).that(parser.parse(json)).isEqualTo(Malformed)
        }
    }

    @Test
    fun `every single member mutation of a secret is answered and never thrown`() {
        val mutations = JsonMutations.mutationsOf(passkeySecretJson(hmacCredentials = hmacCredentialsJson()))

        assertThat(mutations.size).isAtLeast(60)
        mutations.forEach { mutated ->
            assertWithMessage(mutated).that(runCatching { parser.parse(mutated) }.isSuccess).isTrue()
        }
    }

    @Test
    fun `every truncation of a secret is malformed and never thrown`() {
        val secret = passkeySecretJson(hmacCredentials = hmacCredentialsJson())

        secret.indices.forEach { length ->
            val truncated = secret.substring(0, length)
            val result = runCatching { parser.parse(truncated) }

            assertWithMessage(truncated).that(result.isSuccess).isTrue()
            assertWithMessage(truncated).that(result.getOrNull()).isEqualTo(Malformed)
        }
    }

    private fun parsed(json: String): PasskeySecret = (parser.parse(json) as Parsed).options

    private companion object {
        private val REQUIRED_MEMBERS =
            listOf(
                "object_type",
                "resource_type_slug",
                "username",
                "passkey",
            )
        private val REQUIRED_PASSKEY_MEMBERS =
            listOf(
                "rp_id",
                "credential_id",
                "algorithm",
                "private_key",
            )
    }
}
