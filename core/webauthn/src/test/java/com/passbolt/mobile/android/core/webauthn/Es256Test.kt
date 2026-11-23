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
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_COSE_KEY_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_D_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_PKCS8_HEX
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import java.math.BigInteger
import java.security.KeyPairGenerator
import java.security.PrivateKey
import java.security.PublicKey
import java.security.Signature
import java.security.interfaces.ECPrivateKey
import java.security.interfaces.ECPublicKey
import java.security.spec.ECGenParameterSpec
import java.security.spec.InvalidKeySpecException

class Es256Test : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val es256: Es256 by inject()
    private val keyMaterial: PasskeyKeyMaterialGenerator by inject()

    @Test
    fun `cose key of the WebAuthn specification example key is the 77 byte vector`() {
        val cose = es256.coseEncodedPublicKey(TestVectors.rfc8152PublicKey())

        assertThat(cose.toHex()).isEqualTo(RFC8152_COSE_KEY_HEX)
        assertThat(cose).hasLength(77)
    }

    @Test
    fun `cose key coordinates are fixed to 32 bytes whatever the integer encoding produces`() {
        var sawSignByte = false
        var sawShortCoordinate = false
        var attempts = 0
        while (!(sawSignByte && sawShortCoordinate) && attempts < MAX_KEY_ATTEMPTS) {
            val publicKey = keyMaterial.generateKeyPair().public as ECPublicKey
            val rawX = publicKey.w.affineX.toByteArray()
            sawSignByte = sawSignByte || rawX.size > 32
            sawShortCoordinate = sawShortCoordinate || rawX.size < 32

            val cose = es256.coseEncodedPublicKey(publicKey)

            assertThat(cose).hasLength(77)
            assertThat(cose.copyOfRange(0, 10).toHex()).isEqualTo("a5010203262001215820")
            assertThat(cose.copyOfRange(10, 42)).isEqualTo(publicKey.w.affineX.toUnsigned32Bytes())
            assertThat(cose.copyOfRange(42, 45).toHex()).isEqualTo("225820")
            assertThat(cose.copyOfRange(45, 77)).isEqualTo(publicKey.w.affineY.toUnsigned32Bytes())
            attempts++
        }
        assertThat(sawSignByte).isTrue()
        assertThat(sawShortCoordinate).isTrue()
    }

    @Test
    fun `cose encoding refuses keys that are not EC keys`() {
        val notEc =
            object : PublicKey {
                override fun getAlgorithm() = "RSA"

                override fun getFormat() = "X.509"

                override fun getEncoded() = ByteArray(0)
            }

        assertThrows(IllegalArgumentException::class.java) { es256.coseEncodedPublicKey(notEc) }
    }

    @Test
    fun `the specification example private key signs what its public key verifies with DER output`() {
        val signedData = ByteArray(64) { it.toByte() }

        val signature = es256.sign(TestVectors.rfc8152PrivateKey(), signedData)

        assertThat(signature[0]).isEqualTo(0x30.toByte())
        assertThat(verify(TestVectors.rfc8152PublicKey(), signedData, signature)).isTrue()
    }

    @Test
    fun `a signature does not verify over different data`() {
        val signature = es256.sign(TestVectors.rfc8152PrivateKey(), ByteArray(64) { it.toByte() })

        assertThat(verify(TestVectors.rfc8152PublicKey(), ByteArray(64) { (it + 1).toByte() }, signature)).isFalse()
    }

    @Test
    fun `a private key round tripped through PKCS8 signs what the public key verifies`() {
        val keyPair = keyMaterial.generateKeyPair()
        val imported = es256.importPrivateKey(keyPair.private.encoded)
        val signedData = ByteArray(37) { 3 } + ByteArray(32) { 7 }

        val signature = es256.sign(imported, signedData)

        assertThat(imported.encoded).isEqualTo(keyPair.private.encoded)
        assertThat(verify(keyPair.public, signedData, signature)).isTrue()
    }

    @Test
    fun `the specification example private key round trips through PKCS8 to the same scalar`() {
        val original = TestVectors.rfc8152PrivateKey()

        val imported = es256.importPrivateKey(original.encoded)

        assertThat(imported.encoded).isEqualTo(original.encoded)
        assertThat(imported.algorithm).isEqualTo("EC")
    }

    @Test
    fun `bytes that are not a PKCS8 key are refused`() {
        assertThrows(InvalidKeySpecException::class.java) { es256.importPrivateKey(ByteArray(10) { 1 }) }
        assertThrows(InvalidKeySpecException::class.java) { es256.importPrivateKey(ByteArray(0)) }
    }

    @Test
    fun `cose algorithm is the ES256 identifier`() {
        assertThat(Es256.COSE_ALGORITHM).isEqualTo(-7)
    }

    @Test
    fun `the specification example key in PKCS8 imports to the same scalar on P-256`() {
        val imported = es256.importPrivateKey(RFC8152_PKCS8_HEX.hexToBytes())

        assertThat((imported as ECPrivateKey).s).isEqualTo(BigInteger(RFC8152_D_HEX, 16))
        assertThat(es256.isP256(imported)).isTrue()
    }

    @Test
    fun `only keys on the P-256 curve pass the curve check`() {
        val p384 =
            KeyPairGenerator
                .getInstance("EC")
                .apply { initialize(ECGenParameterSpec("secp384r1")) }
                .generateKeyPair()
                .private
        val notEc =
            object : PrivateKey {
                override fun getAlgorithm() = "RSA"

                override fun getFormat() = "PKCS#8"

                override fun getEncoded() = ByteArray(0)
            }

        assertThat(es256.isP256(TestVectors.rfc8152PrivateKey())).isTrue()
        assertThat(es256.isP256(keyMaterial.generateKeyPair().private)).isTrue()
        assertThat(es256.isP256(p384)).isFalse()
        assertThat(es256.isP256(notEc)).isFalse()
    }

    private fun verify(
        publicKey: PublicKey,
        data: ByteArray,
        signature: ByteArray,
    ): Boolean =
        Signature.getInstance("SHA256withECDSA").run {
            initVerify(publicKey)
            update(data)
            verify(signature)
        }

    private fun BigInteger.toUnsigned32Bytes() = toString(16).padStart(64, '0').hexToBytes()

    private companion object {
        private const val MAX_KEY_ATTEMPTS = 4096
    }
}
