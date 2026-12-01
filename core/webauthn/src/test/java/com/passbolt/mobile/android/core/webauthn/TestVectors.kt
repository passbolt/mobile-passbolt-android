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

import com.google.gson.JsonObject
import java.math.BigInteger
import java.security.AlgorithmParameters
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.ECParameterSpec
import java.security.spec.ECPoint
import java.security.spec.ECPrivateKeySpec
import java.security.spec.ECPublicKeySpec

internal object TestVectors {
    const val RP_ID = "example.com"
    const val USER_NAME = "ada@example.com"
    const val RP_ID_HASH_HEX = "a379a6f6eeafb9a55e378c118034e2751e682fab9f2d30ab13d2125586ce1947"

    const val RFC8152_X_HEX = "65eda5a12577c2bae829437fe338701a10aaa375e1bb5b5de108de439c08551d"
    const val RFC8152_Y_HEX = "1e52ed75701163f7f9e40ddf9f341b3dc9ba860af7e0ca7ca7e9eecd0084d19c"
    const val RFC8152_D_HEX = "aff907c99f9ad3aae6c4cdf21122bce2bd68b5283e6907154ad911840fa208cf"
    const val RFC8152_COSE_KEY_HEX = "a5010203262001215820" + RFC8152_X_HEX + "225820" + RFC8152_Y_HEX

    const val AAGUID_HEX = "000102030405060708090a0b0c0d0e0f"
    const val CREDENTIAL_ID_HEX = "000102030405060708090a0b0c0d0e0f101112131415161718191a1b1c1d1e1f"
    const val CREDENTIAL_ID_BASE64URL = "AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"
    const val REGISTRATION_AUTHENTICATOR_DATA_HEX =
        RP_ID_HASH_HEX + "5d" + "00000000" + AAGUID_HEX + "0020" + CREDENTIAL_ID_HEX + RFC8152_COSE_KEY_HEX
    const val ASSERTION_AUTHENTICATOR_DATA_HEX = RP_ID_HASH_HEX + "1d" + "00000000"
    const val NONE_ATTESTATION_OBJECT_HEX =
        "a3" + "63666d74" + "646e6f6e65" + "6761747453746d74" + "a0" + "686175746844617461" + "58a4" +
            REGISTRATION_AUTHENTICATOR_DATA_HEX

    const val CHALLENGE_PADDED = "AAECAw=="
    const val CHALLENGE = "AAECAw"
    const val PACKAGE_NAME = "com.example.app"
    const val NATIVE_ORIGIN = "android:apk-key-hash:AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8"
    const val RFC8152_PKCS8_HEX = "3041020100301306072a8648ce3d020106082a8648ce3d030107042730250201010420" + RFC8152_D_HEX
    const val RFC8152_PKCS8_BASE64URL = "MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw"
    const val CRED_WITH_UV_HEX = "202122232425262728292a2b2c2d2e2f303132333435363738393a3b3c3d3e3f"
    const val CRED_WITH_UV_BASE64URL = "ICEiIyQlJicoKSorLC0uLzAxMjM0NTY3ODk6Ozw9Pj8"
    const val CRED_WITHOUT_UV_HEX = "404142434445464748494a4b4c4d4e4f505152535455565758595a5b5c5d5e5f"
    const val CRED_WITHOUT_UV_BASE64URL = "QEFCQ0RFRkdISUpLTE1OT1BRUlNUVVZXWFlaW1xdXl8"

    const val BROWSER_CREATE_CLIENT_DATA_BASE64URL =
        "eyJ0eXBlIjoid2ViYXV0aG4uY3JlYXRlIiwiY2hhbGxlbmdlIjoiQUFFQ0F3Iiwib3JpZ2luIjoiaHR0cHM6Ly9leGFtcGxlLmNv" +
            "bSIsImNyb3NzT3JpZ2luIjpmYWxzZX0"
    const val REGISTRATION_AUTHENTICATOR_DATA_BASE64URL =
        "o3mm9u6vuaVeN4wRgDTidR5oL6ufLTCrE9ISVYbOGUddAAAAAAABAgMEBQYHCAkKCwwNDg8AIAABAgMEBQYHCAkKCwwNDg8QERIT" +
            "FBUWFxgZGhscHR4fpQECAyYgASFYIGXtpaEld8K66ClDf-M4cBoQqqN14btbXeEI3kOcCFUdIlggHlLtdXARY_f55A3fnzQbPcm6" +
            "hgr34Mp8p-nuzQCE0Zw"
    const val NONE_ATTESTATION_OBJECT_BASE64URL =
        "o2NmbXRkbm9uZWdhdHRTdG10oGhhdXRoRGF0YViko3mm9u6vuaVeN4wRgDTidR5oL6ufLTCrE9ISVYbOGUddAAAAAAABAgMEBQYH" +
            "CAkKCwwNDg8AIAABAgMEBQYHCAkKCwwNDg8QERITFBUWFxgZGhscHR4fpQECAyYgASFYIGXtpaEld8K66ClDf-M4cBoQqqN14btb" +
            "XeEI3kOcCFUdIlggHlLtdXARY_f55A3fnzQbPcm6hgr34Mp8p-nuzQCE0Zw"
    const val RFC8152_SPKI_BASE64URL =
        "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEZe2loSV3wrroKUN_4zhwGhCqo3Xhu1td4QjeQ5wIVR0eUu11cBFj9_nkDd-fNBs9" +
            "ybqGCvfgynyn6e7NAITRnA"

    val AAGUID = AAGUID_HEX.hexToBytes()
    val CREDENTIAL_ID = CREDENTIAL_ID_HEX.hexToBytes()
    val BROWSER = WebAuthnCaller.Browser("https://example.com")
    val NATIVE_APP = WebAuthnCaller.NativeApp.fromSigningCertificateHash(PACKAGE_NAME, ByteArray(32) { it.toByte() })

    private val p256: ECParameterSpec =
        AlgorithmParameters
            .getInstance("EC")
            .apply { init(ECGenParameterSpec("secp256r1")) }
            .getParameterSpec(ECParameterSpec::class.java)

    fun rfc8152PublicKey(): PublicKey =
        KeyFactory
            .getInstance("EC")
            .generatePublic(ECPublicKeySpec(ECPoint(BigInteger(RFC8152_X_HEX, 16), BigInteger(RFC8152_Y_HEX, 16)), p256))

    fun rfc8152PrivateKey(): PrivateKey =
        KeyFactory.getInstance("EC").generatePrivate(ECPrivateKeySpec(BigInteger(RFC8152_D_HEX, 16), p256))

    @Suppress("LongParameterList")
    fun passkeySecretJson(
        objectType: String = "PASSBOLT_SECRET_DATA",
        resourceTypeSlug: String = "v5-passkey",
        username: String = USER_NAME,
        rpId: String = RP_ID,
        credentialId: String = CREDENTIAL_ID_BASE64URL,
        algorithm: Int = -7,
        privateKey: String = RFC8152_PKCS8_BASE64URL,
        hmacCredentials: JsonObject? = null,
    ): String =
        JsonObject()
            .apply {
                addProperty("object_type", objectType)
                addProperty("resource_type_slug", resourceTypeSlug)
                addProperty("username", username)
                add(
                    "passkey",
                    JsonObject().apply {
                        addProperty("rp_id", rpId)
                        addProperty("credential_id", credentialId)
                        addProperty("algorithm", algorithm)
                        addProperty("private_key", privateKey)
                        hmacCredentials?.let { add("hmac_credentials", it) }
                    },
                )
            }.toString()

    fun hmacCredentialsJson(
        algorithm: String = "hmac-sha256",
        credWithUv: String = CRED_WITH_UV_BASE64URL,
        credWithoutUv: String = CRED_WITHOUT_UV_BASE64URL,
    ): JsonObject =
        JsonObject().apply {
            addProperty("algorithm", algorithm)
            addProperty("cred_with_uv", credWithUv)
            addProperty("cred_without_uv", credWithoutUv)
        }
}

internal fun ByteArray.toHex() = joinToString("") { "%02x".format(it) }

internal fun String.hexToBytes() = chunked(2).map { it.toInt(16).toByte() }.toByteArray()
