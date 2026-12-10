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
import java.math.BigInteger
import java.security.spec.ECFieldFp

class P256Test {
    @Test
    fun `the parameter spec is secp256r1`() {
        val spec = P256.parameterSpec()

        assertThat(spec.curve.field.fieldSize).isEqualTo(256)
        assertThat((spec.curve.field as ECFieldFp).p).isEqualTo(BigInteger(PRIME_HEX, 16))
        assertThat(spec.order).isEqualTo(BigInteger(ORDER_HEX, 16))
        assertThat(spec.generator.affineX).isEqualTo(BigInteger(GENERATOR_X_HEX, 16))
        assertThat(spec.generator.affineY).isEqualTo(BigInteger(GENERATOR_Y_HEX, 16))
        assertThat(spec.cofactor).isEqualTo(1)
    }

    private companion object {
        private const val PRIME_HEX = "ffffffff00000001000000000000000000000000ffffffffffffffffffffffff"
        private const val ORDER_HEX = "ffffffff00000000ffffffffffffffffbce6faada7179e84f3b9cac2fc632551"
        private const val GENERATOR_X_HEX = "6b17d1f2e12c4247f8bce6e563a440f277037d812deb33a0f4a13945d898c296"
        private const val GENERATOR_Y_HEX = "4fe342e2fe1a7f9b8ee7eb4a7c0f9e162bce33576b315ececbb6406837bf51f5"
    }
}
