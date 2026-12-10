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

package com.passbolt.mobile.android.feature.credentialmanager

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountDataUseCase
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.whenever

class OwnServerMatcherTest {
    private val getSelectedAccountDataUseCase = mock<GetSelectedAccountDataUseCase>()
    private val matcher = OwnServerMatcher(getSelectedAccountDataUseCase)

    @Test
    fun `matches the relying party equal to the selected account host`() {
        givenAccountUrl("https://passbolt.example.com")

        assertThat(matcher.matches("passbolt.example.com")).isTrue()
        assertThat(matcher.matches("example.com")).isFalse()
    }

    @Test
    fun `ignores case`() {
        givenAccountUrl("https://passbolt.example.com")

        assertThat(matcher.matches("PASSBOLT.Example.com")).isTrue()
    }

    @Test
    fun `compares the host of an account url with a port and a tenant path`() {
        givenAccountUrl("https://cloud.passbolt.com:8443/tenant")

        assertThat(matcher.matches("cloud.passbolt.com")).isTrue()
        assertThat(matcher.matches("cloud.passbolt.com:8443")).isFalse()
    }

    @Test
    fun `compares the exact host without a subdomain rule`() {
        givenAccountUrl("https://example.com")

        assertThat(matcher.matches("passbolt.example.com")).isFalse()

        givenAccountUrl("https://passbolt.example.com")

        assertThat(matcher.matches("example.com")).isFalse()
    }

    @Test
    fun `an account url without a host matches nothing`() {
        givenAccountUrl("not a url")

        assertThat(matcher.matches("not a url")).isFalse()
    }

    private fun givenAccountUrl(url: String) {
        whenever(getSelectedAccountDataUseCase.execute(Unit)).thenReturn(accountData(url))
    }

    private fun accountData(url: String) =
        GetSelectedAccountDataUseCase.Output(
            firstName = "First",
            lastName = "Last",
            email = "ada@passbolt.com",
            avatarUrl = null,
            url = url,
            serverId = null,
            label = null,
            role = null,
        )
}
