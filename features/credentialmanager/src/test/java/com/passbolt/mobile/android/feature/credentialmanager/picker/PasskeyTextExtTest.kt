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

package com.passbolt.mobile.android.feature.credentialmanager.picker

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class PasskeyTextExtTest {
    @Test
    fun `a text within the limit is returned unchanged`() {
        assertThat("".cutAtGraphemeBoundary(255)).isEmpty()
        assertThat("a".repeat(255).cutAtGraphemeBoundary(255)).isEqualTo("a".repeat(255))
    }

    @Test
    fun `a longer text is cut to the limit`() {
        assertThat("a".repeat(256).cutAtGraphemeBoundary(255)).isEqualTo("a".repeat(255))
        assertThat("a".repeat(1000).cutAtGraphemeBoundary(255)).isEqualTo("a".repeat(255))
    }

    @Test
    fun `the limit counts code points, so a surrogate pair counts once and is never split`() {
        assertThat(GRINNING_FACE.repeat(255).cutAtGraphemeBoundary(255)).isEqualTo(GRINNING_FACE.repeat(255))
        assertThat(GRINNING_FACE.repeat(256).cutAtGraphemeBoundary(255)).isEqualTo(GRINNING_FACE.repeat(255))
        assertThat(("a".repeat(254) + GRINNING_FACE + GRINNING_FACE).cutAtGraphemeBoundary(255))
            .isEqualTo("a".repeat(254) + GRINNING_FACE)
    }

    @Test
    fun `a letter is not separated from its combining mark, the result is shorter than the limit`() {
        val text = "a".repeat(254) + E_WITH_COMBINING_ACUTE + "z"

        assertThat(text.cutAtGraphemeBoundary(255)).isEqualTo("a".repeat(254))
    }

    @Test
    fun `a combined character that ends exactly at the limit is kept`() {
        val text = "a".repeat(253) + E_WITH_COMBINING_ACUTE + "z"

        assertThat(text.cutAtGraphemeBoundary(255)).isEqualTo("a".repeat(253) + E_WITH_COMBINING_ACUTE)
    }

    @Test
    fun `a single character longer than the limit is cut to nothing`() {
        val text = "e" + COMBINING_ACUTE.repeat(255)

        assertThat(text.cutAtGraphemeBoundary(255)).isEmpty()
    }

    private companion object {
        private const val GRINNING_FACE = "😀"
        private const val COMBINING_ACUTE = "́"
        private const val E_WITH_COMBINING_ACUTE = "é"
    }
}
