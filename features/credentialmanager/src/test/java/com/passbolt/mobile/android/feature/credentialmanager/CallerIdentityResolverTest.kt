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

import android.content.pm.Signature
import androidx.credentials.provider.CallingAppInfo
import androidx.credentials.provider.SigningInfoCompat
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

class CallerIdentityResolverTest {
    private val resolver = CallerIdentityResolver(PrivilegedBrowsersAllowlist(ALLOWLIST))

    @Test
    fun `a browser on the privileged list keeps the origin it set`() {
        val browser = callingAppInfo(BROWSER_PACKAGE, listOf(FIRST_CERTIFICATE), originPopulated = true)
        whenever(browser.getOrigin(ALLOWLIST)).thenReturn(ORIGIN)

        assertThat(resolver.resolve(browser)).isEqualTo(CallerIdentity(Browser(ORIGIN), listOf(FIRST_FINGERPRINT)))
    }

    @Test
    fun `a caller without origin is a native app and the privileged list is not consulted`() {
        val nativeApp = callingAppInfo(NATIVE_PACKAGE, listOf(FIRST_CERTIFICATE))

        assertThat(resolver.resolve(nativeApp))
            .isEqualTo(CallerIdentity(NativeApp(NATIVE_PACKAGE, FIRST_APK_KEY_HASH), listOf(FIRST_FINGERPRINT)))
        verify(nativeApp, never()).getOrigin(any())
    }

    @Test
    fun `an origin set by a caller outside the list is dropped and the caller is a native app`() {
        val impostor = callingAppInfo(NATIVE_PACKAGE, listOf(FIRST_CERTIFICATE), originPopulated = true)
        whenever(impostor.getOrigin(ALLOWLIST)).thenThrow(IllegalStateException())

        assertThat(resolver.resolve(impostor))
            .isEqualTo(CallerIdentity(NativeApp(NATIVE_PACKAGE, FIRST_APK_KEY_HASH), listOf(FIRST_FINGERPRINT)))
    }

    @Test
    fun `a malformed list makes a caller that set an origin a native app`() {
        val browser = callingAppInfo(BROWSER_PACKAGE, listOf(FIRST_CERTIFICATE), originPopulated = true)
        whenever(browser.getOrigin(ALLOWLIST)).thenThrow(IllegalArgumentException())

        assertThat(resolver.resolve(browser))
            .isEqualTo(CallerIdentity(NativeApp(BROWSER_PACKAGE, FIRST_APK_KEY_HASH), listOf(FIRST_FINGERPRINT)))
    }

    @Test
    fun `every signer's fingerprint is exposed and the first signer gives the apk key hash`() {
        val nativeApp = callingAppInfo(NATIVE_PACKAGE, listOf(FIRST_CERTIFICATE, SECOND_CERTIFICATE))

        val identity = resolver.resolve(nativeApp)

        assertThat(identity?.caller).isEqualTo(NativeApp(NATIVE_PACKAGE, FIRST_APK_KEY_HASH))
        assertThat(identity?.signingCertificateFingerprints)
            .containsExactly(FIRST_FINGERPRINT, SECOND_FINGERPRINT)
            .inOrder()
    }

    @Test
    fun `a caller without signing certificate cannot be identified`() {
        val unsigned = callingAppInfo(NATIVE_PACKAGE, emptyList(), originPopulated = true)

        assertThat(resolver.resolve(unsigned)).isNull()
        verify(unsigned, never()).getOrigin(any())
    }

    private fun callingAppInfo(
        callerPackageName: String,
        certificates: List<ByteArray>,
        originPopulated: Boolean = false,
    ): CallingAppInfo {
        val signatures = certificates.map { certificate -> mock<Signature> { on { toByteArray() } doReturn certificate } }
        val compat = mock<SigningInfoCompat> { on { apkContentsSigners } doReturn signatures }
        return mock {
            on { packageName } doReturn callerPackageName
            on { signingInfoCompat } doReturn compat
            on { isOriginPopulated() } doReturn originPopulated
        }
    }

    private companion object {
        private const val ALLOWLIST = """{"apps": []}"""
        private const val ORIGIN = "https://example.com"
        private const val BROWSER_PACKAGE = "com.android.chrome"
        private const val NATIVE_PACKAGE = "com.example.app"
        private val FIRST_CERTIFICATE = ByteArray(32) { it.toByte() }
        private val SECOND_CERTIFICATE = ByteArray(32) { 0xFF.toByte() }
        private const val FIRST_FINGERPRINT =
            "63:0D:CD:29:66:C4:33:66:91:12:54:48:BB:B2:5B:4F:F4:12:A4:9C:73:2D:B2:C8:AB:C1:B8:58:1B:D7:10:DD"
        private const val SECOND_FINGERPRINT =
            "AF:96:13:76:0F:72:63:5F:BD:B4:4A:5A:0A:63:C3:9F:12:AF:30:F9:50:A6:EE:5C:97:1B:E1:88:E8:9C:40:51"
        private const val FIRST_APK_KEY_HASH = "Yw3NKWbEM2aRElRIu7JbT_QSpJxzLbLIq8G4WBvXEN0"
    }
}
