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
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Valid
import com.passbolt.mobile.android.core.webauthn.TestVectors.CREDENTIAL_ID_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.CRED_WITHOUT_UV_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.CRED_WITHOUT_UV_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.CRED_WITH_UV_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.CRED_WITH_UV_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_D_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_PKCS8_BASE64URL
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_PKCS8_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RP_ID
import com.passbolt.mobile.android.core.webauthn.TestVectors.USER_NAME
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import java.math.BigInteger
import java.security.interfaces.ECPrivateKey

class PasskeySecretEncoderTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val encoder: PasskeySecretEncoder by inject()
    private val validator: PasskeySecretValidator by inject()

    @Test
    fun `a new passkey secret is encoded with every member of the shared structure`() {
        val secret = encoded(newPasskeySecret())

        val passkey = secret["passkey"].asJsonObject

        assertThat(secret.keySet()).containsExactly("object_type", "resource_type_slug", "username", "passkey")
        assertThat(secret["object_type"].asString).isEqualTo("PASSBOLT_SECRET_DATA")
        assertThat(secret["resource_type_slug"].asString).isEqualTo("v5-passkey")
        assertThat(secret["username"].asString).isEqualTo(USER_NAME)
        assertThat(passkey.keySet()).containsExactly("rp_id", "credential_id", "algorithm", "private_key", "hmac_credentials")
        assertThat(passkey["rp_id"].asString).isEqualTo(RP_ID)
        assertThat(passkey["credential_id"].asString).isEqualTo(CREDENTIAL_ID_BASE64URL)
        assertThat(passkey["private_key"].asString).isEqualTo(RFC8152_PKCS8_BASE64URL)
    }

    @Test
    fun `an empty user name is written as an empty string`() {
        val secret = encoded(newPasskeySecret(username = ""))

        assertThat(secret["username"].asJsonPrimitive.isString).isTrue()
        assertThat(secret["username"].asString).isEmpty()
    }

    @Test
    fun `a user display name is written inside the passkey member`() {
        val passkey = encoded(newPasskeySecret(userDisplayName = "Ada Lovelace"))["passkey"].asJsonObject

        assertThat(passkey["user_display_name"].asString).isEqualTo("Ada Lovelace")
    }

    @Test
    fun `a secret without a user display name has no such member`() {
        val passkey = encoded(newPasskeySecret(userDisplayName = null))["passkey"].asJsonObject

        assertThat(passkey.has("user_display_name")).isFalse()
    }

    @Test
    fun `the algorithm is written as the number -7, not as a string`() {
        val secretJson = encoder.encode(newPasskeySecret())

        assertThat(secretJson).contains("\"algorithm\":-7")
        assertThat(encoded(newPasskeySecret())["passkey"].asJsonObject["algorithm"].asJsonPrimitive.isNumber).isTrue()
    }

    @Test
    fun `the hmac credentials name hmac-sha256 and carry both seeds as unpadded base64url`() {
        val hmacCredentials = encoded(newPasskeySecret())["passkey"].asJsonObject["hmac_credentials"].asJsonObject

        assertThat(hmacCredentials.keySet()).containsExactly("algorithm", "cred_with_uv", "cred_without_uv")
        assertThat(hmacCredentials["algorithm"].asString).isEqualTo("hmac-sha256")
        assertThat(hmacCredentials["cred_with_uv"].asString).isEqualTo(CRED_WITH_UV_BASE64URL)
        assertThat(hmacCredentials["cred_without_uv"].asString).isEqualTo(CRED_WITHOUT_UV_BASE64URL)
    }

    @Test
    fun `an encoded secret validates back to the key and the seed for a verified user`() {
        val validation = validator.validate(encoder.encode(newPasskeySecret()), USER_NAME, RP_ID, CREDENTIAL_ID_BASE64URL)

        val valid = validation as Valid
        assertThat((valid.privateKey as ECPrivateKey).s).isEqualTo(BigInteger(RFC8152_D_HEX, 16))
        assertThat(valid.credWithUv!!.toHex()).isEqualTo(CRED_WITH_UV_HEX)
    }

    @Test
    fun `encoding leaves the key material to the caller to wipe`() {
        val secret = newPasskeySecret()

        encoder.encode(secret)

        assertThat(secret.pkcs8PrivateKey.toHex()).isEqualTo(RFC8152_PKCS8_HEX)
        assertThat(secret.credWithUv.toHex()).isEqualTo(CRED_WITH_UV_HEX)
        assertThat(secret.credWithoutUv.toHex()).isEqualTo(CRED_WITHOUT_UV_HEX)
    }

    private fun encoded(secret: NewPasskeySecret): JsonObject = JsonParser.parseString(encoder.encode(secret)).asJsonObject

    private fun newPasskeySecret(
        username: String = USER_NAME,
        userDisplayName: String? = null,
    ) = NewPasskeySecret(
        username = username,
        rpId = RP_ID,
        credentialId = CREDENTIAL_ID_BASE64URL,
        userDisplayName = userDisplayName,
        pkcs8PrivateKey = RFC8152_PKCS8_HEX.hexToBytes(),
        credWithUv = CRED_WITH_UV_HEX.hexToBytes(),
        credWithoutUv = CRED_WITHOUT_UV_HEX.hexToBytes(),
    )
}
