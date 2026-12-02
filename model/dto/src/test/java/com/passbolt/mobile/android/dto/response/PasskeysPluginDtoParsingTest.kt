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

package com.passbolt.mobile.android.dto.response

import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import org.junit.Test

class PasskeysPluginDtoParsingTest {
    private val gson = Gson()

    @Test
    fun `interception enabled is read as true`() {
        val plugins = parse("""{"passkeyResourceTypes":{"userVerificationPolicy":"strict","interceptionEnabled":true}}""")

        assertThat(plugins.passkeyResourceTypes?.interceptionEnabled).isTrue()
    }

    @Test
    fun `interception disabled is read as false`() {
        val plugins = parse("""{"passkeyResourceTypes":{"userVerificationPolicy":"strict","interceptionEnabled":false}}""")

        assertThat(plugins.passkeyResourceTypes?.interceptionEnabled).isFalse()
    }

    @Test
    fun `a server that sends no passkeys plugin gives no passkeys settings`() {
        val plugins = parse("""{"folders":{"enabled":true}}""")

        assertThat(plugins.passkeyResourceTypes).isNull()
    }

    @Test
    fun `a passkeys plugin without the interception member gives no value`() {
        val plugins = parse("""{"passkeyResourceTypes":{"userVerificationPolicy":"strict"}}""")

        assertThat(plugins.passkeyResourceTypes).isNotNull()
        assertThat(plugins.passkeyResourceTypes?.interceptionEnabled).isNull()
    }

    @Test
    fun `a null interception member gives no value`() {
        val plugins = parse("""{"passkeyResourceTypes":{"interceptionEnabled":null}}""")

        assertThat(plugins.passkeyResourceTypes?.interceptionEnabled).isNull()
    }

    private fun parse(pluginsJson: String): PluginsDto = gson.fromJson(pluginsJson, PluginsDto::class.java)
}
