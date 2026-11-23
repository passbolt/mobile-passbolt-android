/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2021 Passbolt SA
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

package com.passbolt.mobile.android.core.autofill.accessibility

import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.passbolt.mobile.android.common.ResourceDimenProvider
import com.passbolt.mobile.android.core.autofill.system.AutofillField
import com.passbolt.mobile.android.core.autofill.system.AutofillHintsFactory
import com.passbolt.mobile.android.core.autofill.system.BrowserSignatureVerifier
import com.passbolt.mobile.android.core.navigation.AutofillType
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class AccessibilityOperationsProviderTest {
    private val resourceDimenProvider = mock<ResourceDimenProvider>()
    private val autofillHintsFactory = mock<AutofillHintsFactory>()
    private val browserSignatureVerifier = mock<BrowserSignatureVerifier>()
    private lateinit var provider: AccessibilityOperationsProvider

    @Before
    fun setUp() {
        whenever(autofillHintsFactory.getHintValues(AutofillField.TOTP))
            .thenReturn(arrayOf("otp", "totp", "one-time-code"))
        whenever(autofillHintsFactory.getHintValues(AutofillField.PASSWORD))
            .thenReturn(arrayOf("password", "passphrase", "pass"))
        whenever(autofillHintsFactory.getHintValues(AutofillField.USERNAME))
            .thenReturn(arrayOf("username", "email", "mail", "login"))

        provider =
            AccessibilityOperationsProvider(
                resourceDimenProvider,
                autofillHintsFactory,
                TrustedBrowserPackages(),
                browserSignatureVerifier,
            )
    }

    @Test
    fun `getUri reads the address bar of an allow-listed browser with a verified signature`() {
        whenever(browserSignatureVerifier.isTrustedBrowser("com.android.chrome")).thenReturn(true)
        val root =
            mock<AccessibilityNodeInfo> {
                on { packageName } doReturn "com.android.chrome"
                on { findAccessibilityNodeInfosByViewId("com.android.chrome:id/url_bar") } doReturn emptyList()
            }

        val result = provider.getUri(root)

        assertThat(result).isNull()
        verify(root).findAccessibilityNodeInfosByViewId("com.android.chrome:id/url_bar")
    }

    @Test
    fun `getUri treats an allow-listed browser with an unverified signature as a plain app`() {
        whenever(browserSignatureVerifier.isTrustedBrowser("com.android.chrome")).thenReturn(false)
        val root = mock<AccessibilityNodeInfo> { on { packageName } doReturn "com.android.chrome" }

        val result = provider.getUri(root)

        assertThat(result).isEqualTo("androidapp://com.android.chrome")
        verify(root, never()).findAccessibilityNodeInfosByViewId(any())
    }

    @Test
    fun `getUri identifies a package that is not allow-listed by its name without a signature check`() {
        val root = mock<AccessibilityNodeInfo> { on { packageName } doReturn "com.example.spoofer" }

        val result = provider.getUri(root)

        assertThat(result).isEqualTo("androidapp://com.example.spoofer")
        verify(browserSignatureVerifier, never()).isTrustedBrowser(anyOrNull())
    }

    @Test
    fun `getUri adds the https scheme to an address shown without a scheme`() {
        val root = createBrowserRoot(address = "example.com/login")

        val result = provider.getUri(root)

        assertThat(result).isEqualTo("https://example.com/login")
    }

    @Test
    fun `getUri keeps an address shown with the https scheme unchanged`() {
        val root = createBrowserRoot(address = "https://example.com/login")

        val result = provider.getUri(root)

        assertThat(result).isEqualTo("https://example.com/login")
    }

    @Test
    fun `getUri keeps an address shown with the http scheme unchanged`() {
        val root = createBrowserRoot(address = "http://example.com/login")

        val result = provider.getUri(root)

        assertThat(result).isEqualTo("http://example.com/login")
    }

    @Test
    fun `getUri accepts the address forms a browser displays`() {
        listOf(
            "localhost:3000",
            "192.168.1.10:8443/admin",
            "[::1]:8080",
            "münchen.de/anmelden",
            "example.com/search?q={\"a\":\"b|c\"}",
        ).forEach { address ->
            val result = provider.getUri(createBrowserRoot(address))

            assertWithMessage(address).that(result).isEqualTo("https://$address")
        }
    }

    @Test
    fun `getUri returns no uri for an address with a scheme other than http or https`() {
        listOf(
            "chrome://newtab",
            "file:///sdcard/Download/page.html",
            "content://media/external/file/1",
            "ftp://example.com",
        ).forEach { address ->
            val result = provider.getUri(createBrowserRoot(address))

            assertWithMessage(address).that(result).isNull()
        }
    }

    @Test
    fun `getUri returns no uri for a malformed address`() {
        listOf(
            "",
            "Search or type URL",
            "about:blank",
            "data:text/html,page",
            "view-source:https://example.com",
            "example.com:port",
            "https://",
        ).forEach { address ->
            val result = provider.getUri(createBrowserRoot(address))

            assertWithMessage(address).that(result).isNull()
        }
    }

    @Test
    fun `getUri returns no uri when the address bar of a verified browser has no text`() {
        val root = createBrowserRoot(address = null)

        val result = provider.getUri(root)

        assertThat(result).isNull()
    }

    @Test
    fun `needToAutofill accepts another page of the same site`() {
        val result = provider.needToAutofill("https://example.com/login", "https://example.com/account?tab=1")

        assertThat(result).isTrue()
    }

    @Test
    fun `needToAutofill accepts the same site when only one address states the default port`() {
        val result = provider.needToAutofill("https://example.com", "https://example.com:443")

        assertThat(result).isTrue()
    }

    @Test
    fun `needToAutofill rejects a site with a different host`() {
        val result = provider.needToAutofill("https://site-a.example", "https://site-b.example")

        assertThat(result).isFalse()
    }

    @Test
    fun `needToAutofill rejects a site with a different scheme`() {
        val result = provider.needToAutofill("https://example.com", "http://example.com")

        assertThat(result).isFalse()
    }

    @Test
    fun `needToAutofill rejects a site with a different port`() {
        val result = provider.needToAutofill("https://example.com", "https://example.com:8443")

        assertThat(result).isFalse()
    }

    @Test
    fun `needToAutofill rejects a different site when the address bar shows the scheme`() {
        val pendingFillUri = provider.getUri(createBrowserRoot(address = "https://site-a.example/login"))
        val currentUri = provider.getUri(createBrowserRoot(address = "https://site-b.example/login"))

        val result = provider.needToAutofill(pendingFillUri, currentUri)

        assertThat(result).isFalse()
    }

    @Test
    fun `needToAutofill rejects an app whose package name equals the host of the site`() {
        val result = provider.needToAutofill("https://example.com/login", "androidapp://example.com")

        assertThat(result).isFalse()
    }

    @Test
    fun `needToAutofill rejects a site whose host equals the package name of the app`() {
        val result = provider.needToAutofill("androidapp://example.com", "https://example.com/login")

        assertThat(result).isFalse()
    }

    @Test
    fun `needToAutofill accepts the app the fill was requested from`() {
        val result = provider.needToAutofill("androidapp://com.example.my_app", "androidapp://com.example.my_app")

        assertThat(result).isTrue()
    }

    @Test
    fun `needToAutofill rejects another app`() {
        val result = provider.needToAutofill("androidapp://com.example.app", "androidapp://com.example.other")

        assertThat(result).isFalse()
    }

    @Test
    fun `needToAutofill rejects a missing uri`() {
        assertThat(provider.needToAutofill(null, "https://example.com")).isFalse()
        assertThat(provider.needToAutofill("https://example.com", null)).isFalse()
        assertThat(provider.needToAutofill(null, null)).isFalse()
    }

    @Test
    fun `getTotpNode finds node matching totp hint text`() {
        val totpNode = createNode(hintText = "Enter your OTP code", isPassword = false)
        val otherNode = createNode(hintText = "Enter username", isPassword = false)

        val result = provider.getTotpNode(listOf(otherNode, totpNode))

        assertThat(result).isEqualTo(totpNode)
    }

    @Test
    fun `getTotpNode finds node matching totp content description`() {
        val totpNode =
            createNode(
                contentDescription = "totp field",
                isPassword = false,
            )
        val otherNode = createNode(hintText = "password", isPassword = false)

        val result = provider.getTotpNode(listOf(otherNode, totpNode))

        assertThat(result).isEqualTo(totpNode)
    }

    @Test
    fun `getTotpNode finds node matching totp view id`() {
        val totpNode =
            createNode(
                viewIdResourceName = "com.app:id/otp_input",
                isPassword = false,
            )
        val otherNode = createNode(hintText = "email", isPassword = false)

        val result = provider.getTotpNode(listOf(otherNode, totpNode))

        assertThat(result).isEqualTo(totpNode)
    }

    @Test
    fun `getTotpNode skips password nodes`() {
        val passwordNode =
            createNode(
                hintText = "Enter one-time-code",
                isPassword = true,
            )
        val otherNode = createNode(hintText = "username", isPassword = false)

        val result = provider.getTotpNode(listOf(passwordNode, otherNode))

        assertThat(result).isNull()
    }

    @Test
    fun `getTotpNode returns null when no match`() {
        val node1 = createNode(hintText = "username", isPassword = false)
        val node2 = createNode(hintText = "password", isPassword = true)

        val result = provider.getTotpNode(listOf(node1, node2))

        assertThat(result).isNull()
    }

    @Test
    fun `getPasswordNode uses keyword list`() {
        val passphraseNode = createNode(hintText = "Enter passphrase", isPassword = false)
        val otherNode = createNode(hintText = "username", isPassword = false)

        val result = provider.getPasswordNode(listOf(otherNode, passphraseNode))

        assertThat(result).isEqualTo(passphraseNode)
    }

    @Test
    fun `getUsernameNode uses keyword list`() {
        val emailNode = createNode(hintText = "Enter your mail address", isPassword = false)
        val otherNode = createNode(hintText = "something", isPassword = false)

        val result = provider.getUsernameNode(listOf(otherNode, emailNode), null)

        assertThat(result).isEqualTo(emailNode)
    }

    @Test
    fun `matchesKeywords is case insensitive`() {
        val uppercaseNode = createNode(hintText = "Enter your OTP CODE here", isPassword = false)

        val result = provider.getTotpNode(listOf(uppercaseNode))

        assertThat(result).isEqualTo(uppercaseNode)
    }

    @Test
    fun `classifyAutofillType returns CREDENTIALS when only username + password found`() {
        val (root, event) =
            createTree(
                createEditTextNode(hintText = "username", windowId = 1),
                createEditTextNode(hintText = "password", windowId = 1, isPassword = true),
            )
        assertThat(provider.classifyAutofillType(root, event)).isEqualTo(AutofillType.CREDENTIALS)
    }

    @Test
    fun `classifyAutofillType returns TOTP when only totp found`() {
        val (root, event) =
            createTree(
                createEditTextNode(hintText = "otp code", windowId = 1),
            )
        assertThat(provider.classifyAutofillType(root, event)).isEqualTo(AutofillType.TOTP)
    }

    @Test
    fun `classifyAutofillType returns CREDENTIALS_AND_TOTP when username + password + totp found`() {
        val (root, event) =
            createTree(
                createEditTextNode(hintText = "username", windowId = 1),
                createEditTextNode(hintText = "password", windowId = 1, isPassword = true),
                createEditTextNode(hintText = "otp code", windowId = 1),
            )
        assertThat(provider.classifyAutofillType(root, event)).isEqualTo(AutofillType.CREDENTIALS_AND_TOTP)
    }

    @Test
    fun `classifyAutofillType returns null when no fields found`() {
        val (root, event) = createTree()
        assertThat(provider.classifyAutofillType(root, event)).isNull()
    }

    // Fix in release 3.4.1 should prevent the StackOverflowError crash reported in Play Console:
    // https://play.google.com/console/u/0/developers/6981067101532377663/app/4975521299215488239/vitals/crashes/00dbba9defc0f8a0a09a05124548856c/details?days=28&isUserPerceived=true
    // TODO monitor the crash in Play Console after the 3.4.1 rollout
    @Test
    fun `getAllNodes terminates when a child references its ancestor`() {
        val event = mock<AccessibilityEvent> { on { this.windowId } doReturn 1 }
        val root =
            mock<AccessibilityNodeInfo> {
                on { childCount } doReturn 1
                on { className } doReturn "android.widget.FrameLayout"
            }
        val editText = createEditTextNode(hintText = "username", windowId = 1)
        val container =
            mock<AccessibilityNodeInfo> {
                on { childCount } doReturn 2
                on { className } doReturn "android.widget.LinearLayout"
            }
        whenever(root.getChild(0)).thenReturn(container)
        whenever(container.getChild(0)).thenReturn(editText)
        whenever(container.getChild(1)).thenReturn(root)

        val outcome = runCatching { provider.getAllNodes(root, event) }

        assertThat(outcome.exceptionOrNull()).isNull()
        assertThat(outcome.getOrNull()).containsExactly(editText)
    }

    private fun createBrowserRoot(address: String?): AccessibilityNodeInfo {
        whenever(browserSignatureVerifier.isTrustedBrowser("com.android.chrome")).thenReturn(true)
        val addressNode = mock<AccessibilityNodeInfo> { on { text } doReturn address }
        return mock<AccessibilityNodeInfo> {
            on { packageName } doReturn "com.android.chrome"
            on { findAccessibilityNodeInfosByViewId("com.android.chrome:id/url_bar") } doReturn listOf(addressNode)
        }
    }

    private fun createNode(
        hintText: String? = null,
        contentDescription: String? = null,
        viewIdResourceName: String? = null,
        isPassword: Boolean = false,
    ): AccessibilityNodeInfo =
        mock<AccessibilityNodeInfo> {
            on { this.hintText } doReturn hintText
            on { this.contentDescription } doReturn contentDescription
            on { this.viewIdResourceName } doReturn viewIdResourceName
            on { this.isPassword } doReturn isPassword
        }

    private fun createEditTextNode(
        hintText: String? = null,
        windowId: Int = 1,
        isPassword: Boolean = false,
    ): AccessibilityNodeInfo =
        mock<AccessibilityNodeInfo> {
            on { this.hintText } doReturn hintText
            on { this.contentDescription } doReturn null
            on { this.viewIdResourceName } doReturn null
            on { this.className } doReturn "android.widget.EditText"
            on { this.windowId } doReturn windowId
            on { this.isPassword } doReturn isPassword
            on { this.childCount } doReturn 0
        }

    private fun createTree(vararg children: AccessibilityNodeInfo): Pair<AccessibilityNodeInfo, AccessibilityEvent> {
        val root =
            mock<AccessibilityNodeInfo> {
                on { childCount } doReturn children.size
                on { className } doReturn "android.widget.FrameLayout"
            }
        children.forEachIndexed { i, child -> whenever(root.getChild(i)).thenReturn(child) }
        val event = mock<AccessibilityEvent> { on { this.windowId } doReturn 1 }
        return root to event
    }
}
