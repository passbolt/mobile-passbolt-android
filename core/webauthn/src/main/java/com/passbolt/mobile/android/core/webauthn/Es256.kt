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

import kotlinx.serialization.ExperimentalSerializationApi
import kotlinx.serialization.Serializable
import kotlinx.serialization.cbor.ByteString
import kotlinx.serialization.cbor.Cbor
import kotlinx.serialization.cbor.CborLabel
import kotlinx.serialization.encodeToByteArray
import java.math.BigInteger
import java.security.KeyFactory
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECParameterSpec
import java.security.spec.PKCS8EncodedKeySpec

@OptIn(ExperimentalSerializationApi::class)
class Es256(
    private val cbor: Cbor,
    private val p256: ECParameterSpec,
) {
    fun coseEncodedPublicKey(publicKey: PublicKey): ByteArray {
        require(publicKey is ECPublicKey) { "ES256 needs an EC public key" }
        val point = publicKey.w
        return cbor.encodeToByteArray(
            CoseEc2PublicKey(
                keyType = COSE_KEY_TYPE_EC2,
                algorithm = COSE_ALGORITHM,
                curve = COSE_CURVE_P256,
                x = point.affineX.toFixedLengthBytes(),
                y = point.affineY.toFixedLengthBytes(),
            ),
        )
    }

    fun sign(
        privateKey: PrivateKey,
        data: ByteArray,
    ): ByteArray =
        Signature.getInstance(SIGNATURE_ALGORITHM).run {
            initSign(privateKey)
            update(data)
            sign()
        }

    fun importPrivateKey(pkcs8Der: ByteArray): PrivateKey =
        KeyFactory.getInstance(KEY_ALGORITHM).generatePrivate(PKCS8EncodedKeySpec(pkcs8Der))

    fun isP256(privateKey: PrivateKey): Boolean {
        val params = (privateKey as? ECPrivateKey)?.params ?: return false
        return params.curve == p256.curve &&
            params.generator == p256.generator &&
            params.order == p256.order &&
            params.cofactor == p256.cofactor
    }

    private fun BigInteger.toFixedLengthBytes(): ByteArray {
        val raw = toByteArray()
        return when {
            raw.size == COORDINATE_BYTES -> raw
            raw.size > COORDINATE_BYTES -> raw.copyOfRange(raw.size - COORDINATE_BYTES, raw.size)
            else -> ByteArray(COORDINATE_BYTES - raw.size) + raw
        }
    }

    @Serializable
    private class CoseEc2PublicKey(
        @CborLabel(COSE_LABEL_KEY_TYPE)
        val keyType: Int,
        @CborLabel(COSE_LABEL_ALGORITHM)
        val algorithm: Int,
        @CborLabel(COSE_LABEL_CURVE)
        val curve: Int,
        @CborLabel(COSE_LABEL_X)
        @ByteString
        val x: ByteArray,
        @CborLabel(COSE_LABEL_Y)
        @ByteString
        val y: ByteArray,
    )

    companion object {
        const val COSE_ALGORITHM = -7

        internal const val KEY_ALGORITHM = "EC"
        internal const val CURVE = "secp256r1"

        private const val SIGNATURE_ALGORITHM = "SHA256withECDSA"
        private const val COORDINATE_BYTES = 32
        private const val COSE_LABEL_KEY_TYPE = 1L
        private const val COSE_LABEL_ALGORITHM = 3L
        private const val COSE_LABEL_CURVE = -1L
        private const val COSE_LABEL_X = -2L
        private const val COSE_LABEL_Y = -3L
        private const val COSE_KEY_TYPE_EC2 = 2
        private const val COSE_CURVE_P256 = 1
    }
}
