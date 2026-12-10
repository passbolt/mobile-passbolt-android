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
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_ORIGIN
import com.passbolt.mobile.android.core.webauthn.TestVectors.PACKAGE_NAME
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import org.junit.Test

class WebAuthnCallerTest {
    @Test
    fun `a browser falls back to the host of its origin as relying party id`() {
        assertThat(Browser("https://example.com").relyingPartyIdFallback).isEqualTo("example.com")
        assertThat(Browser("https://login.example.com:8443").relyingPartyIdFallback).isEqualTo("login.example.com")
        assertThat(Browser("https://example.com").origin).isEqualTo("https://example.com")
    }

    @Test
    fun `the fallback ignores path, query, port and user info`() {
        assertThat(Browser("https://example.com/login?next=1").relyingPartyIdFallback).isEqualTo("example.com")
        assertThat(Browser("https://user@example.com:8443/").relyingPartyIdFallback).isEqualTo("example.com")
        assertThat(Browser("http://localhost:8080").relyingPartyIdFallback).isEqualTo("localhost")
    }

    @Test
    fun `a browser origin without a host gives no relying party id`() {
        assertThat(Browser("example.com").relyingPartyIdFallback).isNull()
        assertThat(Browser("not an origin").relyingPartyIdFallback).isNull()
        assertThat(Browser("").relyingPartyIdFallback).isNull()
        assertThat(Browser("https://").relyingPartyIdFallback).isNull()
    }

    @Test
    fun `a native app has an apk key hash origin and no relying party id fallback`() {
        val nativeApp = NativeApp.fromSigningCertificateHash(PACKAGE_NAME, ByteArray(32) { it.toByte() })

        assertThat(nativeApp.origin).isEqualTo(NATIVE_ORIGIN)
        assertThat(nativeApp.packageName).isEqualTo(PACKAGE_NAME)
        assertThat(nativeApp.apkKeyHash).isEqualTo("AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8")
        assertThat(nativeApp.relyingPartyIdFallback).isNull()
    }

    @Test
    fun `the apk key hash origin is unpadded base64url of the certificate digest`() {
        val nativeApp = NativeApp.fromSigningCertificateHash(PACKAGE_NAME, byteArrayOf(0xfb.toByte(), 0xff.toByte()))

        assertThat(nativeApp.origin).isEqualTo("android:apk-key-hash:-_8")
    }
}
