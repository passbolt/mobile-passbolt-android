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
import com.passbolt.mobile.android.core.webauthn.TestVectors.NONE_ATTESTATION_OBJECT_HEX
import com.passbolt.mobile.android.core.webauthn.TestVectors.REGISTRATION_AUTHENTICATOR_DATA_HEX
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject

class AttestationObjectEncoderTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val encoder: AttestationObjectEncoder by inject()

    @Test
    fun `the none attestation object is canonical CBOR with fmt attStmt authData`() {
        val attestationObject = encoder.none(REGISTRATION_AUTHENTICATOR_DATA_HEX.hexToBytes())

        assertThat(attestationObject.toHex()).isEqualTo(NONE_ATTESTATION_OBJECT_HEX)
    }

    @Test
    fun `the attestation statement is an empty map and nothing is signed`() {
        val attestationObject = encoder.none(ByteArray(37))

        assertThat(attestationObject.toHex())
            .isEqualTo("a3" + "63666d74" + "646e6f6e65" + "6761747453746d74" + "a0" + "686175746844617461" + "5825" + "00".repeat(37))
    }

    @Test
    fun `authenticator data longer than 255 bytes gets a two byte CBOR length`() {
        val attestationObject = encoder.none(ByteArray(300) { 1 })

        assertThat(attestationObject.toHex())
            .isEqualTo("a3" + "63666d74" + "646e6f6e65" + "6761747453746d74" + "a0" + "686175746844617461" + "59012c" + "01".repeat(300))
    }
}
