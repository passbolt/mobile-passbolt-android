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
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.TestVectors.AAGUID
import com.passbolt.mobile.android.core.webauthn.TestVectors.BROWSER
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_APP
import com.passbolt.mobile.android.core.webauthn.TestVectors.RP_ID
import com.webauthn4j.WebAuthnManager
import com.webauthn4j.credential.CredentialRecordImpl
import com.webauthn4j.data.AuthenticationData
import com.webauthn4j.data.AuthenticationParameters
import com.webauthn4j.data.AuthenticatorTransport
import com.webauthn4j.data.PublicKeyCredentialParameters
import com.webauthn4j.data.PublicKeyCredentialType
import com.webauthn4j.data.RegistrationData
import com.webauthn4j.data.RegistrationParameters
import com.webauthn4j.data.attestation.authenticator.Curve
import com.webauthn4j.data.attestation.authenticator.EC2COSEKey
import com.webauthn4j.data.attestation.statement.COSEAlgorithmIdentifier
import com.webauthn4j.data.attestation.statement.NoneAttestationStatement
import com.webauthn4j.data.client.Origin
import com.webauthn4j.data.client.challenge.DefaultChallenge
import com.webauthn4j.server.ServerProperty
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject

class WebAuthn4jVerificationTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val creationOptionsParser: PasskeyCreationOptionsParser by inject()
    private val requestOptionsParser: PasskeyRequestOptionsParser by inject()
    private val registrationResponseBuilder: RegistrationResponseBuilder by inject()
    private val assertionResponseBuilder: AssertionResponseBuilder by inject()
    private val keyMaterial: PasskeyKeyMaterialGenerator by inject()

    private val webAuthnManager = WebAuthnManager.createNonStrictWebAuthnManager()
    private val keyPair by lazy { keyMaterial.generateKeyPair() }
    private val credentialId by lazy { keyMaterial.generateCredentialId() }
    private val userHandle = ByteArray(16) { (it * 3).toByte() }

    @Test
    fun `a registration produced by the module verifies with webauthn4j`() {
        val registration = verifiedRegistration(BROWSER)

        val attestationObject = registration.attestationObject!!
        val authenticatorData = attestationObject.authenticatorData
        val attestedCredentialData = authenticatorData.attestedCredentialData!!
        val coseKey = attestedCredentialData.getCOSEKey() as EC2COSEKey
        assertThat(attestationObject.format).isEqualTo("none")
        assertThat(attestationObject.attestationStatement).isInstanceOf(NoneAttestationStatement::class.java)
        assertThat(authenticatorData.rpIdHash).isEqualTo(RP_ID.toByteArray().sha256())
        assertThat(authenticatorData.isFlagUP).isTrue()
        assertThat(authenticatorData.isFlagUV).isTrue()
        assertThat(authenticatorData.isFlagBE).isTrue()
        assertThat(authenticatorData.isFlagBS).isTrue()
        assertThat(authenticatorData.isFlagAT).isTrue()
        assertThat(authenticatorData.isFlagED).isFalse()
        assertThat(authenticatorData.signCount).isEqualTo(0L)
        assertThat(attestedCredentialData.aaguid.bytes).isEqualTo(AAGUID)
        assertThat(attestedCredentialData.credentialId).isEqualTo(credentialId)
        assertThat(coseKey.curve).isEqualTo(Curve.SECP256R1)
        assertThat(coseKey.algorithm).isEqualTo(COSEAlgorithmIdentifier.ES256)
        assertThat(coseKey.publicKey!!.encoded).isEqualTo(keyPair.public.encoded)
        assertThat(registration.collectedClientData!!.crossOrigin).isFalse()
        assertThat(registration.clientExtensions!!.credProps!!.rk).isTrue()
        assertThat(registration.transports).containsExactly(AuthenticatorTransport.INTERNAL, AuthenticatorTransport.HYBRID)
    }

    @Test
    fun `a registration for a native caller verifies with webauthn4j against its apk key hash origin`() {
        val registration = verifiedRegistration(NATIVE_APP)

        val attestedCredentialData = registration.attestationObject!!.authenticatorData.attestedCredentialData!!
        assertThat(registration.collectedClientData!!.origin).isEqualTo(Origin.create(NATIVE_APP.origin))
        assertThat(attestedCredentialData.credentialId).isEqualTo(credentialId)
    }

    @Test
    fun `an assertion for a browser caller verifies with webauthn4j against the registered credential`() {
        val registration = verifiedRegistration(BROWSER)

        val authentication = verifiedAssertion(registration, BROWSER)

        val authenticatorData = authentication.authenticatorData!!
        assertThat(authentication.credentialId).isEqualTo(credentialId)
        assertThat(authentication.userHandle).isEqualTo(userHandle)
        assertThat(authenticatorData.isFlagUP).isTrue()
        assertThat(authenticatorData.isFlagUV).isTrue()
        assertThat(authenticatorData.isFlagBE).isTrue()
        assertThat(authenticatorData.isFlagBS).isTrue()
        assertThat(authenticatorData.isFlagAT).isFalse()
        assertThat(authenticatorData.signCount).isEqualTo(0L)
    }

    @Test
    fun `an assertion for a native caller verifies with webauthn4j against its apk key hash origin`() {
        val registration = verifiedRegistration(BROWSER)

        val authentication = verifiedAssertion(registration, NATIVE_APP)

        assertThat(authentication.userHandle).isEqualTo(userHandle)
        assertThat(authentication.collectedClientData!!.origin).isEqualTo(Origin.create(NATIVE_APP.origin))
    }

    @Test
    fun `an assertion signed with another key is rejected by webauthn4j`() {
        val registration = verifiedRegistration(BROWSER)
        val otherKeyPair = keyMaterial.generateKeyPair()
        val options = (requestOptionsParser.parse(requestOptions(ASSERTION_CHALLENGE), BROWSER) as Parsed).options
        val responseJson = assertionResponseBuilder.build(options, BROWSER, credentialId, userHandle, otherKeyPair.private)
        val parameters = authenticationParameters(registration, BROWSER)

        assertThrows(Exception::class.java) { webAuthnManager.verifyAuthenticationResponseJSON(responseJson, parameters) }
    }

    private fun verifiedRegistration(caller: WebAuthnCaller): RegistrationData {
        val options = (creationOptionsParser.parse(creationRequest(REGISTRATION_CHALLENGE), caller) as Parsed).options
        val responseJson = registrationResponseBuilder.build(options, caller, AAGUID, credentialId, keyPair.public)
        val parameters =
            RegistrationParameters(
                serverProperty(caller, REGISTRATION_CHALLENGE),
                listOf(PublicKeyCredentialParameters(PublicKeyCredentialType.PUBLIC_KEY, COSEAlgorithmIdentifier.ES256)),
                true,
                true,
            )
        return webAuthnManager.verifyRegistrationResponseJSON(responseJson, parameters)
    }

    private fun verifiedAssertion(
        registration: RegistrationData,
        caller: WebAuthnCaller,
    ): AuthenticationData {
        val options = (requestOptionsParser.parse(requestOptions(ASSERTION_CHALLENGE), caller) as Parsed).options
        val responseJson = assertionResponseBuilder.build(options, caller, credentialId, userHandle, keyPair.private)
        return webAuthnManager.verifyAuthenticationResponseJSON(responseJson, authenticationParameters(registration, caller))
    }

    private fun authenticationParameters(
        registration: RegistrationData,
        caller: WebAuthnCaller,
    ): AuthenticationParameters {
        val credentialRecord =
            CredentialRecordImpl(
                registration.attestationObject!!,
                registration.collectedClientData,
                registration.clientExtensions,
                registration.transports,
            )
        return AuthenticationParameters(serverProperty(caller, ASSERTION_CHALLENGE), credentialRecord, listOf(credentialId), true, true)
    }

    private fun serverProperty(
        caller: WebAuthnCaller,
        challenge: String,
    ): ServerProperty =
        ServerProperty
            .builder()
            .origin(Origin.create(caller.origin))
            .rpId(RP_ID)
            .challenge(DefaultChallenge(decodeBase64Url(challenge)))
            .build()

    private fun creationRequest(challenge: String) =
        """{"rp":{"id":"$RP_ID","name":"Example"},""" +
            """"user":{"id":"${userHandle.toBase64Url()}","name":"alice","displayName":"Alice"},""" +
            """"challenge":"$challenge","pubKeyCredParams":[{"type":"public-key","alg":-7}]}"""

    private fun requestOptions(challenge: String) =
        """{"rpId":"$RP_ID","challenge":"$challenge","allowCredentials":[{"type":"public-key","id":"${credentialId.toBase64Url()}"}]}"""

    private companion object {
        private const val REGISTRATION_CHALLENGE = "cmVnaXN0cmF0aW9uLWNoYWxsZW5nZS0x"
        private const val ASSERTION_CHALLENGE = "YXNzZXJ0aW9uLWNoYWxsZW5nZS0x"
    }
}
