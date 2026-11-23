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

class PassboltAaguidTest {
    @Test
    fun `the aaguid is the placeholder value until the registered passbolt aaguid is handed over`() {
        assertThat(PassboltAaguid.VALUE).isEqualTo("7a5f0d3c-2b7e-4c1a-9e6d-0f1b2c3d4e5f")
        assertThat(PassboltAaguid.bytes().toHex()).isEqualTo("7a5f0d3c2b7e4c1a9e6d0f1b2c3d4e5f")
    }

    @Test
    fun `the aaguid is the sixteen bytes of the uuid in big endian order`() {
        val bytes = PassboltAaguid.bytes()

        assertThat(bytes).hasLength(16)
        assertThat(bytes.first()).isEqualTo(0x7a.toByte())
        assertThat(bytes.last()).isEqualTo(0x5f.toByte())
    }

    @Test
    fun `every call hands out a fresh array so a caller cannot alter the constant`() {
        val first = PassboltAaguid.bytes()
        first.fill(0)

        assertThat(PassboltAaguid.bytes().toHex()).isEqualTo("7a5f0d3c2b7e4c1a9e6d0f1b2c3d4e5f")
    }
}
