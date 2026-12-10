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
import com.google.gson.JsonNull
import com.google.gson.JsonParser
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Invalid
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.CREDENTIAL_ID_MISMATCH
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.INVALID_HMAC_CREDENTIALS
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.INVALID_PRIVATE_KEY
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.MALFORMED
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.RELYING_PARTY_ID_MISMATCH
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.UNSUPPORTED_ALGORITHM
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.USERNAME_MISMATCH
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Valid
import com.passbolt.mobile.android.core.webauthn.TestVectors.CREDENTIAL_ID_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.CRED_WITHOUT_UV_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.CRED_WITH_UV_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.CRED_WITH_UV_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_D_HEX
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
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.spec.ECGenParameterSpec

class PasskeySecretValidatorTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val validator: PasskeySecretValidator by inject()
    private val es256: Es256 by inject()

    @Test
    fun `a bound secret with the specification key gives the imported P-256 key and no seed`() {
        val valid = validate(passkeySecretJson()) as Valid

        assertThat((valid.privateKey as ECPrivateKey).s).isEqualTo(BigInteger(RFC8152_D_HEX, 16))
        assertThat(valid.credWithUv).isNull()
    }

    @Test
    fun `the imported key signs what the specification public key verifies`() {
        val valid = validate(passkeySecretJson()) as Valid
        val signedData = ByteArray(69) { it.toByte() }

        val signature = es256.sign(valid.privateKey, signedData)

        assertThat(
            Signature.getInstance("SHA256withECDSA").run {
                initVerify(TestVectors.rfc8152PublicKey())
                update(signedData)
                verify(signature)
            },
        ).isTrue()
    }

    @Test
    fun `hmac credentials give the seed for a verified user as its 32 bytes whether padded or not`() {
        val unpadded = validate(passkeySecretJson(hmacCredentials = hmacCredentialsJson())) as Valid
        val paddedCredentials =
            hmacCredentialsJson(credWithUv = "$CRED_WITH_UV_BASE64URL=", credWithoutUv = "$CRED_WITHOUT_UV_BASE64URL=")
        val padded = validate(passkeySecretJson(hmacCredentials = paddedCredentials)) as Valid

        assertThat(unpadded.credWithUv!!.toHex()).isEqualTo(CRED_WITH_UV_HEX)
        assertThat(padded.credWithUv!!.toHex()).isEqualTo(CRED_WITH_UV_HEX)
    }

    @Test
    fun `hmac credentials given as null are malformed`() {
        val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
        secret["passkey"].asJsonObject.add("hmac_credentials", JsonNull.INSTANCE)

        assertThat(validate(secret.toString())).isEqualTo(Invalid(MALFORMED))
    }

    @Test
    fun `hmac credentials missing a member are malformed`() {
        listOf("algorithm", "cred_with_uv", "cred_without_uv").forEach { member ->
            val hmacCredentials = hmacCredentialsJson().apply { remove(member) }

            assertWithMessage(member)
                .that(validate(passkeySecretJson(hmacCredentials = hmacCredentials)))
                .isEqualTo(Invalid(MALFORMED))
        }
    }

    @Test
    fun `hmac credentials naming another algorithm are invalid`() {
        listOf("hmac-sha512", "HMAC-SHA256", "sha256", "").forEach { algorithm ->
            assertWithMessage(algorithm)
                .that(validate(passkeySecretJson(hmacCredentials = hmacCredentialsJson(algorithm = algorithm))))
                .isEqualTo(Invalid(INVALID_HMAC_CREDENTIALS))
        }
    }

    @Test
    fun `hmac credentials whose seeds are not both 32 bytes are invalid`() {
        listOf("***", "", ByteArray(31).toBase64Url(), ByteArray(33).toBase64Url()).forEach { seed ->
            assertWithMessage("cred_with_uv $seed")
                .that(validate(passkeySecretJson(hmacCredentials = hmacCredentialsJson(credWithUv = seed))))
                .isEqualTo(Invalid(INVALID_HMAC_CREDENTIALS))
            assertWithMessage("cred_without_uv $seed")
                .that(validate(passkeySecretJson(hmacCredentials = hmacCredentialsJson(credWithoutUv = seed))))
                .isEqualTo(Invalid(INVALID_HMAC_CREDENTIALS))
        }
    }

    @Test
    fun `a base64url value with a line break makes the secret unusable`() {
        listOf("$CREDENTIAL_ID_BASE64URL\n", "$CREDENTIAL_ID_BASE64URL\n$CREDENTIAL_ID_BASE64URL").forEach { credentialId ->
            assertWithMessage("credential_id")
                .that(validate(passkeySecretJson(credentialId = credentialId)))
                .isEqualTo(Invalid(MALFORMED))
        }
        listOf("$RFC8152_PKCS8_BASE64URL\n", "$RFC8152_PKCS8_BASE64URL\n$RFC8152_PKCS8_BASE64URL").forEach { privateKey ->
            assertWithMessage("private_key")
                .that(validate(passkeySecretJson(privateKey = privateKey)))
                .isEqualTo(Invalid(INVALID_PRIVATE_KEY))
        }
        assertWithMessage("cred_with_uv")
            .that(validate(passkeySecretJson(hmacCredentials = hmacCredentialsJson(credWithUv = "$CRED_WITH_UV_BASE64URL\n"))))
            .isEqualTo(Invalid(INVALID_HMAC_CREDENTIALS))
        assertWithMessage("cred_without_uv")
            .that(validate(passkeySecretJson(hmacCredentials = hmacCredentialsJson(credWithoutUv = "$CRED_WITHOUT_UV_BASE64URL\n"))))
            .isEqualTo(Invalid(INVALID_HMAC_CREDENTIALS))
    }

    @Test
    fun `credential ids are compared after base64url normalisation`() {
        assertThat(validate(passkeySecretJson(credentialId = "$CREDENTIAL_ID_BASE64URL="))).isInstanceOf(Valid::class.java)
        assertThat(validator.validate(passkeySecretJson(), USER_NAME, RP_ID, "$CREDENTIAL_ID_BASE64URL="))
            .isInstanceOf(Valid::class.java)
    }

    @Test
    fun `a relying party id that differs from the metadata is a mismatch`() {
        listOf("evil.com", "Example.com", "www.example.com", "").forEach { rpId ->
            assertWithMessage(rpId).that(validate(passkeySecretJson(rpId = rpId))).isEqualTo(Invalid(RELYING_PARTY_ID_MISMATCH))
        }
        assertThat(validator.validate(passkeySecretJson(), USER_NAME, "sub.example.com", CREDENTIAL_ID_BASE64URL))
            .isEqualTo(Invalid(RELYING_PARTY_ID_MISMATCH))
    }

    @Test
    fun `a user name that differs from the metadata is a mismatch`() {
        listOf("bob@example.com", "Ada@example.com", "ada@example.com ", " ada@example.com", "").forEach { username ->
            assertWithMessage(username).that(validate(passkeySecretJson(username = username))).isEqualTo(Invalid(USERNAME_MISMATCH))
        }
        listOf("bob@example.com", "ADA@EXAMPLE.COM", "").forEach { metadataUsername ->
            assertWithMessage(metadataUsername)
                .that(validator.validate(passkeySecretJson(), metadataUsername, RP_ID, CREDENTIAL_ID_BASE64URL))
                .isEqualTo(Invalid(USERNAME_MISMATCH))
        }
    }

    @Test
    fun `an empty user name in both the secret and the metadata is bound`() {
        assertThat(validator.validate(passkeySecretJson(username = ""), "", RP_ID, CREDENTIAL_ID_BASE64URL))
            .isInstanceOf(Valid::class.java)
    }

    @Test
    fun `the example of the specification is valid and gives its key and its seed for a verified user`() {
        val valid =
            validator.validate(
                decryptedSecretJson = SPECIFICATION_EXAMPLE_SECRET,
                metadataUsername = "alice@example.com",
                metadataRpId = "example.com",
                metadataCredentialId = "yuDS1TCepE-VXzAgRc2VJw",
            ) as Valid

        assertThat(es256.isP256(valid.privateKey)).isTrue()
        assertThat(valid.credWithUv!!.toBase64Url()).isEqualTo("4Kq6Bm8-l_UqCF_YNagyT6J2HxKa5DAGjbBFJbdrlQE")
    }

    @Test
    fun `a credential id that differs from the metadata is a mismatch`() {
        assertThat(validate(passkeySecretJson(credentialId = "BAUG"))).isEqualTo(Invalid(CREDENTIAL_ID_MISMATCH))
        listOf("BAUG", "***", "").forEach { metadataCredentialId ->
            assertWithMessage(metadataCredentialId)
                .that(validator.validate(passkeySecretJson(), USER_NAME, RP_ID, metadataCredentialId))
                .isEqualTo(Invalid(CREDENTIAL_ID_MISMATCH))
        }
    }

    @Test
    fun `only ES256 is supported`() {
        listOf(RS256, ES384, EDDSA, 7, 0).forEach { algorithm ->
            assertWithMessage(algorithm.toString())
                .that(validate(passkeySecretJson(algorithm = algorithm)))
                .isEqualTo(Invalid(UNSUPPORTED_ALGORITHM))
        }
    }

    @Test
    fun `an algorithm given as a string is malformed`() {
        listOf("ES256", "-7").forEach { algorithm ->
            val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
            secret["passkey"].asJsonObject.addProperty("algorithm", algorithm)

            assertWithMessage(algorithm).that(validate(secret.toString())).isEqualTo(Invalid(MALFORMED))
        }
    }

    @Test
    fun `a private key that is not a P-256 PKCS8 key is invalid`() {
        val p384 = generatedPrivateKey("EC") { initialize(ECGenParameterSpec("secp384r1")) }
        val rsa = generatedPrivateKey("RSA") { initialize(1024) }

        listOf("***", "", "AAECAw", ByteArray(67).toBase64Url(), p384, rsa).forEach { privateKey ->
            assertWithMessage(privateKey)
                .that(validate(passkeySecretJson(privateKey = privateKey)))
                .isEqualTo(Invalid(INVALID_PRIVATE_KEY))
        }
    }

    @Test
    fun `a member the client does not understand does not make the secret invalid`() {
        listOf("resource_type_id", "large_blob", "cred_blob", "counter", "description", "user_handle").forEach { member ->
            val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
            secret.addProperty(member, "x")
            secret["passkey"].asJsonObject.addProperty(member, "x")

            assertWithMessage(member).that(validate(secret.toString())).isInstanceOf(Valid::class.java)
        }
    }

    @Test
    fun `a member the client does not understand inside the hmac credentials does not make the secret invalid`() {
        val hmacCredentials = hmacCredentialsJson().apply { addProperty("cred_with_pin", "x") }

        val valid = validate(passkeySecretJson(hmacCredentials = hmacCredentials)) as Valid

        assertThat(valid.credWithUv!!.toHex()).isEqualTo(CRED_WITH_UV_HEX)
    }

    @Test
    fun `a secret carrying the resource type id the app writes into every v5 secret is valid`() {
        val secret = JsonParser.parseString(passkeySecretJson()).asJsonObject
        secret.addProperty("resource_type_id", "resource-type-id")

        assertThat(validate(secret.toString())).isInstanceOf(Valid::class.java)
    }

    @Test
    fun `a secret the parser refuses is malformed`() {
        val missingMember = JsonParser.parseString(passkeySecretJson()).asJsonObject
        missingMember["passkey"].asJsonObject.remove("rp_id")

        assertThat(validate(missingMember.toString())).isEqualTo(Invalid(MALFORMED))
        assertThat(validate(passkeySecretJson(credentialId = "***"))).isEqualTo(Invalid(MALFORMED))
        assertThat(validate(passkeySecretJson(resourceTypeSlug = "v5-default"))).isEqualTo(Invalid(MALFORMED))
        assertThat(validate("")).isEqualTo(Invalid(MALFORMED))
    }

    @Test
    fun `the binding is checked before any key material is decoded`() {
        val brokenCredentials = hmacCredentialsJson(credWithUv = "***")

        assertThat(validate(passkeySecretJson(rpId = "evil.com", privateKey = "***"))).isEqualTo(Invalid(RELYING_PARTY_ID_MISMATCH))
        assertThat(validate(passkeySecretJson(credentialId = "BAUG", privateKey = "***"))).isEqualTo(Invalid(CREDENTIAL_ID_MISMATCH))
        assertThat(validate(passkeySecretJson(username = "bob@example.com", privateKey = "***"))).isEqualTo(Invalid(USERNAME_MISMATCH))
        assertThat(validate(passkeySecretJson(algorithm = RS256, privateKey = "***"))).isEqualTo(Invalid(UNSUPPORTED_ALGORITHM))
        assertThat(validate(passkeySecretJson(rpId = "evil.com", hmacCredentials = brokenCredentials)))
            .isEqualTo(Invalid(RELYING_PARTY_ID_MISMATCH))
    }

    @Test
    fun `every single member mutation of a secret is answered and never thrown`() {
        val mutations = JsonMutations.mutationsOf(passkeySecretJson(hmacCredentials = hmacCredentialsJson()))

        assertThat(mutations.size).isAtLeast(60)
        mutations.forEach { mutated ->
            assertWithMessage(mutated).that(runCatching { validate(mutated) }.isSuccess).isTrue()
        }
    }

    private fun validate(secretJson: String) = validator.validate(secretJson, USER_NAME, RP_ID, CREDENTIAL_ID_BASE64URL)

    private fun generatedPrivateKey(
        algorithm: String,
        initialize: KeyPairGenerator.() -> Unit,
    ): String {
        val keyPair = KeyPairGenerator.getInstance(algorithm).apply(initialize).generateKeyPair()
        return keyPair.private.encoded.toBase64Url()
    }

    private companion object {
        private const val RS256 = -257
        private const val ES384 = -35
        private const val EDDSA = -8
        private const val SPECIFICATION_EXAMPLE_PRIVATE_KEY =
            "MIGHAgEAMBMGByqGSM49AgEGCCqGSM49AwEHBG0wawIBAQQguHI-5zZwXwevH0ygppdhTAlk2cjtLF" +
                "2zE9iRjEyvGaChRANCAAS4os8mjfeCHpB4oL_F6b8lnsXVAiM1BhAm2ZszurCdU01PVaKuCZlUzguei" +
                "Ik6bDLl60K03ykfhnHfcqiwSWsz"
        private const val SPECIFICATION_EXAMPLE_SECRET =
            """
            {
                "object_type": "PASSBOLT_SECRET_DATA",
                "resource_type_slug": "v5-passkey",
                "username": "alice@example.com",
                "passkey": {
                    "rp_id": "example.com",
                    "credential_id": "yuDS1TCepE-VXzAgRc2VJw",
                    "algorithm": -7,
                    "private_key": "$SPECIFICATION_EXAMPLE_PRIVATE_KEY",
                    "user_display_name": "Alice Martin",
                    "hmac_credentials": {
                        "algorithm": "hmac-sha256",
                        "cred_with_uv": "4Kq6Bm8-l_UqCF_YNagyT6J2HxKa5DAGjbBFJbdrlQE",
                        "cred_without_uv": "_xRz7NJyQFi8hVFLoITHvgl2qI_BJOk7YNNfTuhS6wE"
                    }
                }
            }
            """
    }
}
