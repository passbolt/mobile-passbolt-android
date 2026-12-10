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
import com.passbolt.mobile.android.core.webauthn.TestVectors.RP_ID
import com.passbolt.mobile.android.core.webauthn.TestVectors.RP_ID_HASH_HEX
import org.junit.Test

class ByteArrayExtTest {
    @Test
    fun `base64url encoding matches the RFC 4648 vectors without padding`() {
        assertThat("".toByteArray().toBase64Url()).isEqualTo("")
        assertThat("f".toByteArray().toBase64Url()).isEqualTo("Zg")
        assertThat("fo".toByteArray().toBase64Url()).isEqualTo("Zm8")
        assertThat("foo".toByteArray().toBase64Url()).isEqualTo("Zm9v")
        assertThat("foob".toByteArray().toBase64Url()).isEqualTo("Zm9vYg")
        assertThat("fooba".toByteArray().toBase64Url()).isEqualTo("Zm9vYmE")
        assertThat("foobar".toByteArray().toBase64Url()).isEqualTo("Zm9vYmFy")
    }

    @Test
    fun `base64url encoding uses the url safe alphabet`() {
        assertThat(byteArrayOf(0xfb.toByte(), 0xff.toByte()).toBase64Url()).isEqualTo("-_8")
    }

    @Test
    fun `base64url encoding round trips through decoding`() {
        val bytes = ByteArray(256) { it.toByte() }

        assertThat(decodeBase64Url(bytes.toBase64Url())).isEqualTo(bytes)
    }

    @Test
    fun `sha256 matches the known digests`() {
        assertThat(RP_ID.toByteArray().sha256().toHex()).isEqualTo(RP_ID_HASH_HEX)
        assertThat(ByteArray(0).sha256().toHex()).isEqualTo("e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855")
        assertThat("abc".toByteArray().sha256().toHex()).isEqualTo("ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad")
    }

    @Test
    fun `sha256 is always 32 bytes and does not touch its input`() {
        val input = ByteArray(1000) { 5 }

        val digest = input.sha256()

        assertThat(digest).hasLength(32)
        assertThat(input).isEqualTo(ByteArray(1000) { 5 })
    }
}
