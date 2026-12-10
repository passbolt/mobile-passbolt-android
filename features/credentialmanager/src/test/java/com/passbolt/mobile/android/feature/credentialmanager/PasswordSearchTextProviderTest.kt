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
import com.google.common.truth.Truth.assertWithMessage
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.AndroidApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.WebOrigin
import org.junit.Test

class PasswordSearchTextProviderTest {
    private val provider = PasswordSearchTextProvider()

    @Test
    fun `a web origin gives the words of the last two host labels`() {
        assertThat(provider.provide(WebOrigin("https://login.my-site.com"))).isEqualTo("my site com")
        assertThat(provider.provide(WebOrigin("https://example.com"))).isEqualTo("example com")
        assertThat(provider.provide(WebOrigin("https://shop.example.co.uk"))).isEqualTo("co uk")
    }

    @Test
    fun `a single label host gives its own words`() {
        assertThat(provider.provide(WebOrigin("http://nas"))).isEqualTo("nas")
    }

    @Test
    fun `the port is ignored`() {
        assertThat(provider.provide(WebOrigin("http://nas:8080"))).isEqualTo("nas")
        assertThat(provider.provide(WebOrigin("https://login.example.com:8443"))).isEqualTo("example com")
    }

    @Test
    fun `an IPv4 literal gives every part of the address`() {
        assertThat(provider.provide(WebOrigin("https://192.168.1.10:8443"))).isEqualTo("192 168 1 10")
    }

    @Test
    fun `an IPv6 literal gives every part of the address`() {
        assertThat(provider.provide(WebOrigin("https://[2001:db8::1]"))).isEqualTo("2001 db8 1")
        assertThat(provider.provide(WebOrigin("https://[2001:db8::1]:8443"))).isEqualTo("2001 db8 1")
    }

    @Test
    fun `hyphens and underscores separate words`() {
        assertThat(provider.provide(WebOrigin("https://my-account.example-shop.com"))).isEqualTo("example shop com")
        assertThat(provider.provide(AndroidApp("com.example.my_app"))).isEqualTo("androidapp com example my app")
    }

    @Test
    fun `an android app gives the androidapp word followed by the words of its package`() {
        assertThat(provider.provide(AndroidApp("com.example.app"))).isEqualTo("androidapp com example app")
    }

    @Test
    fun `upper case is folded, so no word reads as a search operator`() {
        assertThat(provider.provide(WebOrigin("https://NOT.Example.COM"))).isEqualTo("example com")
        assertThat(provider.provide(AndroidApp("com.Example.OR"))).isEqualTo("androidapp com example or")
    }

    @Test
    fun `an origin without a readable host gives the words of the whole origin`() {
        assertThat(provider.provide(WebOrigin("not an origin"))).isEqualTo("not an origin")
    }

    @Test
    fun `the text holds letters, digits and single spaces only`() {
        listOf(
            WebOrigin("https://login.my-site.com:8443"),
            WebOrigin("https://[2001:db8::1]:8443"),
            WebOrigin("http://192.168.1.10"),
            WebOrigin("search \"*(): operators"),
            AndroidApp("com.example.my_app"),
        ).forEach { target ->
            assertWithMessage(target.uri).that(provider.provide(target)).matches("[a-z0-9]+( [a-z0-9]+)*")
        }
    }
}
