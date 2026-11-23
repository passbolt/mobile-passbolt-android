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
import org.junit.Test
import java.security.SecureRandom
import java.security.interfaces.ECPublicKey

class PasskeyKeyMaterialGeneratorTest {
    @Test
    fun `generated key pairs are P-256 keys on the platform provider`() {
        val keyPair = PasskeyKeyMaterialGenerator(SecureRandom()).generateKeyPair()

        assertThat(keyPair.public).isInstanceOf(ECPublicKey::class.java)
        val curve = (keyPair.public as ECPublicKey).params.curve
        assertThat(curve.field.fieldSize).isEqualTo(256)
        assertThat(keyPair.private.format).isEqualTo("PKCS#8")
        assertThat(keyPair.public.format).isEqualTo("X.509")
    }

    @Test
    fun `key pair generation draws from the supplied random`() {
        val realRandom = SecureRandom()
        val random = RecordingSecureRandom { realRandom.nextBytes(it) }

        PasskeyKeyMaterialGenerator(random).generateKeyPair()

        assertThat(random.nextBytesCalls).isGreaterThan(0)
    }

    @Test
    fun `credential ids are 32 bytes drawn from the supplied random`() {
        val random = RecordingSecureRandom { bytes -> bytes.indices.forEach { bytes[it] = it.toByte() } }

        val credentialId = PasskeyKeyMaterialGenerator(random).generateCredentialId()

        assertThat(credentialId).isEqualTo(ByteArray(32) { it.toByte() })
        assertThat(random.nextBytesCalls).isEqualTo(1)
    }

    @Test
    fun `credential ids differ between calls with a real random`() {
        val generator = PasskeyKeyMaterialGenerator(SecureRandom())

        val first = generator.generateCredentialId()
        val second = generator.generateCredentialId()

        assertThat(first).hasLength(32)
        assertThat(second).hasLength(32)
        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun `hmac seeds are 32 bytes drawn from the supplied random`() {
        val random = RecordingSecureRandom { bytes -> bytes.indices.forEach { bytes[it] = it.toByte() } }

        val seed = PasskeyKeyMaterialGenerator(random).generateHmacSeed()

        assertThat(seed).isEqualTo(ByteArray(32) { it.toByte() })
        assertThat(random.nextBytesCalls).isEqualTo(1)
    }

    @Test
    fun `hmac seeds differ between calls with a real random`() {
        val generator = PasskeyKeyMaterialGenerator(SecureRandom())

        val first = generator.generateHmacSeed()
        val second = generator.generateHmacSeed()

        assertThat(first).hasLength(32)
        assertThat(second).hasLength(32)
        assertThat(first).isNotEqualTo(second)
    }

    @Test
    fun `a generated private key encodes to 90 to 256 base64url characters`() {
        val keyPair = PasskeyKeyMaterialGenerator(SecureRandom()).generateKeyPair()

        val encodedPrivateKey = keyPair.private.encoded.toBase64Url()
        assertThat(encodedPrivateKey.length).isIn(90..256)
    }

    private class RecordingSecureRandom(
        private val fill: (ByteArray) -> Unit,
    ) : SecureRandom() {
        var nextBytesCalls = 0
            private set

        override fun nextBytes(bytes: ByteArray) {
            nextBytesCalls++
            fill(bytes)
        }
    }
}
