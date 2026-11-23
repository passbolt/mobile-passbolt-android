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

package com.passbolt.mobile.android.assetlinks

import com.google.common.truth.Truth.assertThat
import org.junit.Test

class StatementListUrlTest {
    @Test
    fun `builds the https statement list url of a domain`() {
        assertThat(StatementListUrl.of("example.com").toString()).isEqualTo("https://example.com/.well-known/assetlinks.json")
    }

    @Test
    fun `keeps the port of a domain`() {
        assertThat(StatementListUrl.of("example.com:8443").toString())
            .isEqualTo("https://example.com:8443/.well-known/assetlinks.json")
    }

    @Test
    fun `canonicalises the host`() {
        assertThat(StatementListUrl.of("Example.COM")).isEqualTo(StatementListUrl.of("example.com"))
        assertThat(StatementListUrl.of("example.com:443")).isEqualTo(StatementListUrl.of("example.com"))
    }

    @Test
    fun `refuses ip address literals`() {
        listOf("10.0.2.2", "10.0.2.2:8443", "[::1]", "[2001:db8::1]:8443", "2001:db8::1", "::1").forEach { domain ->
            assertThat(StatementListUrl.of(domain)).isNull()
        }
    }

    @Test
    fun `refuses malformed domains and ports`() {
        val domains =
            listOf(
                "",
                "exa mple.com",
                "example.com/path",
                "https://example.com",
                "example.com:",
                "example.com:0",
                "example.com:65536",
                "example.com:https",
            )

        domains.forEach { domain ->
            assertThat(StatementListUrl.of(domain)).isNull()
        }
    }
}
