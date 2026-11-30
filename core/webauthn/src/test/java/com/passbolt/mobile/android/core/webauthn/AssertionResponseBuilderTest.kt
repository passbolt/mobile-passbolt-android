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
import com.google.gson.JsonObject
import com.google.gson.JsonParser
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.TestVectors.ASSERTION_AUTHENTICATOR_DATA_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.BROWSER
import com.passbolt.mobile.android.core.webauthn.TestVectors.CHALLENGE_PADDED
import com.passbolt.mobile.android.core.webauthn.TestVectors.CREDENTIAL_ID
import com.passbolt.mobile.android.core.webauthn.TestVectors.CREDENTIAL_ID_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_APP
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_ORIGIN
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import java.security.InvalidKeyException
import java.security.PrivateKey
import java.security.Signature

class AssertionResponseBuilderTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val parser: PasskeyRequestOptionsParser by inject()
    private val builder: AssertionResponseBuilder by inject()

    private val privateKey = TestVectors.rfc8152PrivateKey()
    private val publicKey = TestVectors.rfc8152PublicKey()
    private val userHandle = decodeBase64Url("dXNlci0x")

    @Test
    fun `the credential envelope is the platform public-key credential with empty extension results`() {
        val response = assertionResponse(BROWSER)

        assertThat(response["id"].asString).isEqualTo(CREDENTIAL_ID_BASE64URL)
        assertThat(response["rawId"].asString).isEqualTo(CREDENTIAL_ID_BASE64URL)
        assertThat(response["type"].asString).isEqualTo("public-key")
        assertThat(response["authenticatorAttachment"].asString).isEqualTo("platform")
        assertThat(response["clientExtensionResults"].asJsonObject.size()).isEqualTo(0)
    }

    @Test
    fun `the response members are in the WebAuthn order`() {
        val response = assertionResponse(BROWSER)

        assertThat(response.keySet())
            .containsExactly("id", "rawId", "type", "authenticatorAttachment", "clientExtensionResults", "response")
            .inOrder()
        assertThat(response["response"].asJsonObject.keySet())
            .containsExactly("clientDataJSON", "authenticatorData", "signature", "userHandle")
            .inOrder()
    }

    @Test
    fun `the user handle is returned unchanged`() {
        val response = assertionResponse(BROWSER)["response"].asJsonObject

        assertThat(response["userHandle"].asString).isEqualTo("dXNlci0x")
        assertThat(decodeBase64Url(response["userHandle"].asString)).isEqualTo(userHandle)
    }

    @Test
    fun `authenticator data is the 37 byte vector with flags 0x1D and a zero counter`() {
        val response = assertionResponse(BROWSER)["response"].asJsonObject

        assertThat(decodeBase64Url(response["authenticatorData"].asString).toHex()).isEqualTo(ASSERTION_AUTHENTICATOR_DATA_HEX)
    }

    @Test
    fun `a native app gets client data with its package name signed over the hash of that client data`() {
        val response = assertionResponse(NATIVE_APP)["response"].asJsonObject
        val clientData = decodeBase64Url(response["clientDataJSON"].asString)

        assertThat(String(clientData, Charsets.UTF_8))
            .isEqualTo(
                """{"type":"webauthn.get","challenge":"AAECAw","origin":"$NATIVE_ORIGIN",""" +
                    """"crossOrigin":false,"androidPackageName":"com.example.app"}""",
            )
        assertThat(verifies(response, clientData.sha256())).isTrue()
    }

    @Test
    fun `a browser without a supplied hash is signed over the hash of the app client data`() {
        val response = assertionResponse(BROWSER)["response"].asJsonObject

        assertThat(verifies(response, decodeBase64Url(response["clientDataJSON"].asString).sha256())).isTrue()
    }

    @Test
    fun `a browser supplied client data hash is signed instead of the app client data`() {
        val suppliedHash = ByteArray(32) { 9 }

        val response = assertionResponse(BROWSER, suppliedHash)["response"].asJsonObject

        assertThat(verifies(response, suppliedHash)).isTrue()
        assertThat(verifies(response, decodeBase64Url(response["clientDataJSON"].asString).sha256())).isFalse()
    }

    @Test
    fun `a client data hash supplied by a native app is ignored`() {
        val suppliedHash = ByteArray(32) { 9 }

        val response = assertionResponse(NATIVE_APP, suppliedHash)["response"].asJsonObject

        assertThat(verifies(response, decodeBase64Url(response["clientDataJSON"].asString).sha256())).isTrue()
        assertThat(verifies(response, suppliedHash)).isFalse()
    }

    @Test
    fun `the signature is DER encoded`() {
        val signature = decodeBase64Url(assertionResponse(BROWSER)["response"].asJsonObject["signature"].asString)

        assertThat(signature[0]).isEqualTo(0x30.toByte())
    }

    @Test
    fun `two assertions over the same request carry different signatures and the same signed data`() {
        val first = assertionResponse(BROWSER)["response"].asJsonObject
        val second = assertionResponse(BROWSER)["response"].asJsonObject

        assertThat(first["signature"].asString).isNotEqualTo(second["signature"].asString)
        assertThat(first["authenticatorData"].asString).isEqualTo(second["authenticatorData"].asString)
        assertThat(first["clientDataJSON"].asString).isEqualTo(second["clientDataJSON"].asString)
    }

    @Test
    fun `a key that is not an EC key is refused and no response is built`() {
        val notEc =
            object : PrivateKey {
                override fun getAlgorithm() = "RSA"

                override fun getFormat() = "PKCS#8"

                override fun getEncoded() = ByteArray(0)
            }
        val options = (parser.parse(requestOptions(), BROWSER) as Parsed).options

        assertThrows(InvalidKeyException::class.java) { builder.build(options, BROWSER, CREDENTIAL_ID, userHandle, notEc) }
    }

    @Test
    fun `prf results are returned as unpadded base64url in the extension results`() {
        val prf = PasskeyPrfOutput(results = PasskeyPrfValues(ByteArray(32) { 1 }, ByteArray(32) { 2 }))

        val extensionResults = assertionResponse(BROWSER, prf = prf)["clientExtensionResults"].asJsonObject

        assertThat(extensionResults.toString())
            .isEqualTo(
                """{"prf":{"results":{"first":"AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE",""" +
                    """"second":"AgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgI"}}}""",
            )
    }

    @Test
    fun `a single prf result has no second member`() {
        val prf = PasskeyPrfOutput(results = PasskeyPrfValues(ByteArray(32) { 1 }, null))

        val extensionResults = assertionResponse(BROWSER, prf = prf)["clientExtensionResults"].asJsonObject

        assertThat(extensionResults.toString())
            .isEqualTo("""{"prf":{"results":{"first":"AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE"}}}""")
    }

    @Test
    fun `a prf output without results is an empty prf member`() {
        val extensionResults = assertionResponse(BROWSER, prf = PasskeyPrfOutput())["clientExtensionResults"].asJsonObject

        assertThat(extensionResults.toString()).isEqualTo("""{"prf":{}}""")
    }

    @Test
    fun `a prf output that is not enabled carries only enabled false`() {
        val extensionResults = assertionResponse(BROWSER, prf = PasskeyPrfOutput(enabled = false))["clientExtensionResults"].asJsonObject

        assertThat(extensionResults.toString()).isEqualTo("""{"prf":{"enabled":false}}""")
    }

    @Test
    fun `a prf output changes neither the authenticator data nor what is signed`() {
        val prf = PasskeyPrfOutput(results = PasskeyPrfValues(ByteArray(32) { 1 }, null))

        val response = assertionResponse(BROWSER, prf = prf)["response"].asJsonObject

        assertThat(decodeBase64Url(response["authenticatorData"].asString).toHex()).isEqualTo(ASSERTION_AUTHENTICATOR_DATA_HEX)
        assertThat(verifies(response, decodeBase64Url(response["clientDataJSON"].asString).sha256())).isTrue()
    }

    private fun assertionResponse(
        caller: WebAuthnCaller,
        suppliedClientDataHash: ByteArray? = null,
        prf: PasskeyPrfOutput? = null,
    ): JsonObject {
        val options = (parser.parse(requestOptions(), caller) as Parsed).options
        val json = builder.build(options, caller, CREDENTIAL_ID, userHandle, privateKey, suppliedClientDataHash, prf)
        return JsonParser.parseString(json).asJsonObject
    }

    private fun verifies(
        response: JsonObject,
        clientDataHash: ByteArray,
    ): Boolean =
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(publicKey)
            update(decodeBase64Url(response["authenticatorData"].asString) + clientDataHash)
            verify(decodeBase64Url(response["signature"].asString))
        }

    private fun requestOptions() =
        """{"rpId":"example.com","challenge":"$CHALLENGE_PADDED",""" +
            """"allowCredentials":[{"type":"public-key","id":"$CREDENTIAL_ID_BASE64URL"}]}"""
}
