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
import com.passbolt.mobile.android.core.webauthn.TestVectors.AAGUID
import com.passbolt.mobile.android.core.webauthn.TestVectors.BROWSER
import com.passbolt.mobile.android.core.webauthn.TestVectors.BROWSER_CREATE_CLIENT_DATA_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.CHALLENGE_PADDED
import com.passbolt.mobile.android.core.webauthn.TestVectors.CREDENTIAL_ID
import com.passbolt.mobile.android.core.webauthn.TestVectors.CREDENTIAL_ID_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_APP
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_ORIGIN
import com.passbolt.mobile.android.core.webauthn.TestVectors.NONE_ATTESTATION_OBJECT_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.NONE_ATTESTATION_OBJECT_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.REGISTRATION_AUTHENTICATOR_DATA_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.REGISTRATION_AUTHENTICATOR_DATA_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_SPKI_BASE64URL
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject

class RegistrationResponseBuilderTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val parser: PasskeyCreationOptionsParser by inject()
    private val builder: RegistrationResponseBuilder by inject()

    private val publicKey = TestVectors.rfc8152PublicKey()

    @Test
    fun `the full response for the specification key is byte exact`() {
        val json = builder.build(creationOptions(BROWSER), BROWSER, AAGUID, CREDENTIAL_ID, publicKey)

        assertThat(json)
            .isEqualTo(
                """{"id":"$CREDENTIAL_ID_BASE64URL","rawId":"$CREDENTIAL_ID_BASE64URL","type":"public-key",""" +
                    """"authenticatorAttachment":"platform","clientExtensionResults":{"credProps":{"rk":true}},""" +
                    """"response":{"clientDataJSON":"$BROWSER_CREATE_CLIENT_DATA_BASE64URL",""" +
                    """"attestationObject":"$NONE_ATTESTATION_OBJECT_BASE64URL","transports":["internal","hybrid"],""" +
                    """"authenticatorData":"$REGISTRATION_AUTHENTICATOR_DATA_BASE64URL","publicKeyAlgorithm":-7,""" +
                    """"publicKey":"$RFC8152_SPKI_BASE64URL"}}""",
            )
    }

    @Test
    fun `the credential envelope is the platform public-key credential with the credential id`() {
        val response = registrationResponse(BROWSER)

        assertThat(response["id"].asString).isEqualTo(CREDENTIAL_ID_BASE64URL)
        assertThat(response["rawId"].asString).isEqualTo(CREDENTIAL_ID_BASE64URL)
        assertThat(response["type"].asString).isEqualTo("public-key")
        assertThat(response["authenticatorAttachment"].asString).isEqualTo("platform")
    }

    @Test
    fun `the response members are in the WebAuthn order`() {
        val response = registrationResponse(BROWSER)

        assertThat(response.keySet())
            .containsExactly("id", "rawId", "type", "authenticatorAttachment", "clientExtensionResults", "response")
            .inOrder()
        assertThat(response["response"].asJsonObject.keySet())
            .containsExactly("clientDataJSON", "attestationObject", "transports", "authenticatorData", "publicKeyAlgorithm", "publicKey")
            .inOrder()
    }

    @Test
    fun `credProps rk is true in every registration response`() {
        assertThat(registrationResponse(BROWSER)["clientExtensionResults"].asJsonObject["credProps"].asJsonObject["rk"].asBoolean)
            .isTrue()
        assertThat(registrationResponse(NATIVE_APP)["clientExtensionResults"].asJsonObject["credProps"].asJsonObject["rk"].asBoolean)
            .isTrue()
    }

    @Test
    fun `transports are internal and hybrid and the algorithm is ES256`() {
        val response = registrationResponse(BROWSER)["response"].asJsonObject

        assertThat(response["transports"].asJsonArray.map { it.asString }).containsExactly("internal", "hybrid").inOrder()
        assertThat(response["publicKeyAlgorithm"].asInt).isEqualTo(-7)
        assertThat(response["publicKey"].asString).isEqualTo(publicKey.encoded.toBase64Url())
    }

    @Test
    fun `authenticator data and the none attestation object are the known vectors`() {
        val response = registrationResponse(BROWSER)["response"].asJsonObject

        assertThat(decodeBase64Url(response["authenticatorData"].asString).toHex()).isEqualTo(REGISTRATION_AUTHENTICATOR_DATA_HEX)
        assertThat(decodeBase64Url(response["attestationObject"].asString).toHex()).isEqualTo(NONE_ATTESTATION_OBJECT_HEX)
    }

    @Test
    fun `client data has the create type, the unpadded challenge and the browser origin`() {
        val clientDataJson = clientDataJson(registrationResponse(BROWSER))

        assertThat(clientDataJson)
            .isEqualTo("""{"type":"webauthn.create","challenge":"AAECAw","origin":"https://example.com","crossOrigin":false}""")
    }

    @Test
    fun `client data for a native app carries its package name and apk key hash origin`() {
        val clientData = JsonParser.parseString(clientDataJson(registrationResponse(NATIVE_APP))).asJsonObject

        assertThat(clientData["origin"].asString).isEqualTo(NATIVE_ORIGIN)
        assertThat(clientData["androidPackageName"].asString).isEqualTo("com.example.app")
        assertThat(clientData["crossOrigin"].asBoolean).isFalse()
    }

    @Test
    fun `the relying party id of the options is the one hashed into the authenticator data`() {
        val options = (parser.parse(creationRequest(rpId = "login.example.com"), BROWSER) as Parsed).options

        val response = JsonParser.parseString(builder.build(options, BROWSER, AAGUID, CREDENTIAL_ID, publicKey)).asJsonObject
        val authenticatorData = decodeBase64Url(response["response"].asJsonObject["authenticatorData"].asString)

        assertThat(authenticatorData.copyOfRange(0, 32)).isEqualTo("login.example.com".toByteArray().sha256())
    }

    @Test
    fun `an enabled prf output follows credProps in the extension results`() {
        val extensionResults = registrationResponse(BROWSER, PasskeyPrfOutput(enabled = true))["clientExtensionResults"].asJsonObject

        assertThat(extensionResults.toString()).isEqualTo("""{"credProps":{"rk":true},"prf":{"enabled":true}}""")
    }

    @Test
    fun `prf results at registration are returned as unpadded base64url next to enabled`() {
        val prf = PasskeyPrfOutput(enabled = true, results = PasskeyPrfValues(ByteArray(32) { 1 }, ByteArray(32) { 2 }))

        val extensionResults = registrationResponse(BROWSER, prf)["clientExtensionResults"].asJsonObject

        assertThat(extensionResults["prf"].asJsonObject.toString())
            .isEqualTo(
                """{"enabled":true,"results":{"first":"AQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQEBAQE",""" +
                    """"second":"AgICAgICAgICAgICAgICAgICAgICAgICAgICAgICAgI"}}""",
            )
    }

    @Test
    fun `a prf output changes neither the authenticator data nor the attestation object`() {
        val response = registrationResponse(BROWSER, PasskeyPrfOutput(enabled = true))["response"].asJsonObject

        assertThat(decodeBase64Url(response["authenticatorData"].asString).toHex()).isEqualTo(REGISTRATION_AUTHENTICATOR_DATA_HEX)
        assertThat(decodeBase64Url(response["attestationObject"].asString).toHex()).isEqualTo(NONE_ATTESTATION_OBJECT_HEX)
    }

    private fun creationOptions(caller: WebAuthnCaller) = (parser.parse(creationRequest(), caller) as Parsed).options

    private fun registrationResponse(
        caller: WebAuthnCaller,
        prf: PasskeyPrfOutput? = null,
    ): JsonObject =
        JsonParser.parseString(builder.build(creationOptions(caller), caller, AAGUID, CREDENTIAL_ID, publicKey, prf)).asJsonObject

    private fun clientDataJson(response: JsonObject) =
        String(decodeBase64Url(response["response"].asJsonObject["clientDataJSON"].asString), Charsets.UTF_8)

    private fun creationRequest(rpId: String = "example.com") =
        """{"rp":{"id":"$rpId","name":"Example"},"user":{"id":"dXNlci0x","name":"alice","displayName":"Alice"},""" +
            """"challenge":"$CHALLENGE_PADDED","pubKeyCredParams":[{"type":"public-key","alg":-7}]}"""
}
