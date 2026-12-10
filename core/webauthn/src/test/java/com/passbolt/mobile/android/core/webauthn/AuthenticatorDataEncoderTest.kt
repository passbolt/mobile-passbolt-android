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
import com.passbolt.mobile.android.core.webauthn.TestVectors.AAGUID
import com.passbolt.mobile.android.core.webauthn.TestVectors.ASSERTION_AUTHENTICATOR_DATA_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.CREDENTIAL_ID
import com.passbolt.mobile.android.core.webauthn.TestVectors.REGISTRATION_AUTHENTICATOR_DATA_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RFC8152_COSE_KEY_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.RP_ID
import com.passbolt.mobile.android.core.webauthn.TestVectors.RP_ID_HASH_HEX
import org.junit.Assert.assertThrows
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject

class AuthenticatorDataEncoderTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val encoder: AuthenticatorDataEncoder by inject()

    private val coseKey = RFC8152_COSE_KEY_HEX.hexToBytes()

    @Test
    fun `registration authenticator data follows the WebAuthn layout byte for byte`() {
        val authenticatorData =
            encoder.forRegistration(
                rpId = RP_ID,
                aaguid = AAGUID,
                credentialId = CREDENTIAL_ID,
                cosePublicKey = coseKey,
            )

        assertThat(authenticatorData).hasLength(164)
        assertThat(authenticatorData.toHex()).isEqualTo(REGISTRATION_AUTHENTICATOR_DATA_HEX)
    }

    @Test
    fun `registration flags are UP UV BE BS and AT, the 0x5D byte, with a zero counter`() {
        val authenticatorData =
            encoder.forRegistration(
                rpId = RP_ID,
                aaguid = AAGUID,
                credentialId = CREDENTIAL_ID,
                cosePublicKey = coseKey,
            )

        assertThat(authenticatorData.copyOfRange(0, 32).toHex()).isEqualTo(RP_ID_HASH_HEX)
        assertThat(authenticatorData[32].toInt() and 0xFF).isEqualTo(0x5D)
        assertThat(authenticatorData.copyOfRange(33, 37)).isEqualTo(ByteArray(4))
        assertThat(authenticatorData.copyOfRange(37, 53)).isEqualTo(AAGUID)
        assertThat(authenticatorData.copyOfRange(53, 55).toHex()).isEqualTo("0020")
        assertThat(authenticatorData.copyOfRange(55, 87)).isEqualTo(CREDENTIAL_ID)
        assertThat(authenticatorData.copyOfRange(87, 97).toHex()).isEqualTo("a5010203262001215820")
    }

    @Test
    fun `assertion authenticator data is 37 bytes with flags 0x1D and a zero counter`() {
        val authenticatorData = encoder.forAssertion(RP_ID)

        assertThat(authenticatorData).hasLength(37)
        assertThat(authenticatorData.toHex()).isEqualTo(ASSERTION_AUTHENTICATOR_DATA_HEX)
        assertThat(authenticatorData[32].toInt() and 0xFF).isEqualTo(0x1D)
        assertThat(authenticatorData.copyOfRange(33, 37)).isEqualTo(ByteArray(4))
    }

    @Test
    fun `the relying party id is hashed as given`() {
        val authenticatorData = encoder.forAssertion("login.example.com")

        assertThat(authenticatorData.copyOfRange(0, 32).toHex())
            .isEqualTo("0c6ca0839c3a5683557833f618a2556665df2a088964787d53850b4ad4d3bedc")
    }

    @Test
    fun `the credential id length is a two byte big endian prefix`() {
        val oneByte = encoder.forRegistration(RP_ID, AAGUID, ByteArray(1), coseKey)
        val longest = encoder.forRegistration(RP_ID, AAGUID, ByteArray(1023), coseKey)

        assertThat(oneByte.copyOfRange(53, 55).toHex()).isEqualTo("0001")
        assertThat(longest.copyOfRange(53, 55).toHex()).isEqualTo("03ff")
        assertThat(longest).hasLength(37 + 16 + 2 + 1023 + 77)
    }

    @Test
    fun `an AAGUID that is not 16 bytes is refused`() {
        assertThrows(IllegalArgumentException::class.java) { encoder.forRegistration(RP_ID, ByteArray(15), CREDENTIAL_ID, coseKey) }
        assertThrows(IllegalArgumentException::class.java) { encoder.forRegistration(RP_ID, ByteArray(17), CREDENTIAL_ID, coseKey) }
    }

    @Test
    fun `a credential id above 1023 bytes is refused`() {
        assertThrows(IllegalArgumentException::class.java) { encoder.forRegistration(RP_ID, AAGUID, ByteArray(1024), coseKey) }
    }
}
