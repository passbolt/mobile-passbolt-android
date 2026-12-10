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
import org.junit.Assert.assertThrows
import org.junit.Test

class Base64UrlTest {
    @Test
    fun `base64url decoding accepts padded and unpadded input`() {
        assertThat(decodeBase64Url("AAECAw==")).isEqualTo(byteArrayOf(0, 1, 2, 3))
        assertThat(decodeBase64Url("AAECAw")).isEqualTo(byteArrayOf(0, 1, 2, 3))
        assertThat(decodeBase64Url("")).isEmpty()
    }

    @Test
    fun `base64url normalisation re-encodes padded input without padding`() {
        assertThat(normalizeBase64Url("AAECAw==")).isEqualTo("AAECAw")
        assertThat(normalizeBase64Url("AAA=")).isEqualTo("AAA")
        assertThat(normalizeBase64Url("Zm9vYmFy")).isEqualTo("Zm9vYmFy")
    }

    @Test
    fun `base64url decoding rejects the standard alphabet and truncated input`() {
        assertThrows(IllegalArgumentException::class.java) { decodeBase64Url("-_8+") }
        assertThrows(IllegalArgumentException::class.java) { decodeBase64Url("ab/c") }
        assertThrows(IllegalArgumentException::class.java) { decodeBase64Url("A") }
        assertThrows(IllegalArgumentException::class.java) { decodeBase64Url("not base64!") }
    }
}
