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

import android.content.pm.PackageManager
import android.content.pm.Signature
import android.content.pm.SigningInfo
import androidx.credentials.provider.CallingAppInfo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.core.webauthn.sha256
import com.passbolt.mobile.android.core.webauthn.toBase64Url
import org.junit.Assert.assertThrows
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class PrivilegedBrowserOriginTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val signingInfo: SigningInfo = ownSigningInfo()
    private val ownCertificate: Signature = signingInfo.apkContentsSigners.first()
    private val ownFingerprint = fingerprint(ownCertificate)
    private val ownApkKeyHash = ownCertificate.toByteArray().sha256().toBase64Url()
    private val bundledAllowlist = PrivilegedBrowsersAllowlist.bundled(context)

    @Test
    fun aListedBrowserCertificateGetsItsOriginAccepted() {
        val resolver = CallerIdentityResolver(allowlist(BROWSER_PACKAGE, ownFingerprint))

        val identity = resolver.resolve(CallingAppInfo(BROWSER_PACKAGE, signingInfo, ORIGIN))

        assertThat(identity).isEqualTo(CallerIdentity(Browser(ORIGIN), listOf(ownFingerprint)))
    }

    @Test
    fun aListedPackageSignedWithAnotherCertificateIsANativeApp() {
        val resolver = CallerIdentityResolver(allowlist(BROWSER_PACKAGE, OTHER_FINGERPRINT))

        val identity = resolver.resolve(CallingAppInfo(BROWSER_PACKAGE, signingInfo, ORIGIN))

        assertThat(identity).isEqualTo(CallerIdentity(NativeApp(BROWSER_PACKAGE, ownApkKeyHash), listOf(ownFingerprint)))
    }

    @Test
    fun aListedCertificateUnderAnotherPackageNameIsANativeApp() {
        val resolver = CallerIdentityResolver(allowlist(BROWSER_PACKAGE, ownFingerprint))

        val identity = resolver.resolve(CallingAppInfo(OTHER_PACKAGE, signingInfo, ORIGIN))

        assertThat(identity).isEqualTo(CallerIdentity(NativeApp(OTHER_PACKAGE, ownApkKeyHash), listOf(ownFingerprint)))
    }

    @Test
    fun aMalformedListMakesACallerWithOriginANativeApp() {
        val resolver = CallerIdentityResolver(PrivilegedBrowsersAllowlist(MALFORMED_ALLOWLIST))

        val identity = resolver.resolve(CallingAppInfo(BROWSER_PACKAGE, signingInfo, ORIGIN))

        assertThat(identity).isEqualTo(CallerIdentity(NativeApp(BROWSER_PACKAGE, ownApkKeyHash), listOf(ownFingerprint)))
    }

    @Test
    fun aCallerWithoutOriginIsANativeAppWithTheApkKeyHashOfItsCertificate() {
        val resolver = CallerIdentityResolver(bundledAllowlist)

        val identity = resolver.resolve(CallingAppInfo(OTHER_PACKAGE, signingInfo))

        assertThat(identity).isEqualTo(CallerIdentity(NativeApp(OTHER_PACKAGE, ownApkKeyHash), listOf(ownFingerprint)))
    }

    @Test
    fun theBundledListIsAcceptedByThePlatformParser() {
        val unlistedBrowser = CallingAppInfo(OTHER_PACKAGE, signingInfo, ORIGIN)

        assertThrows(IllegalStateException::class.java) { unlistedBrowser.getOrigin(bundledAllowlist.json) }
        assertThat(CallerIdentityResolver(bundledAllowlist).resolve(unlistedBrowser)?.caller)
            .isEqualTo(NativeApp(OTHER_PACKAGE, ownApkKeyHash))
    }

    @Suppress("DEPRECATION")
    private fun ownSigningInfo(): SigningInfo =
        context.packageManager
            .getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            .signingInfo!!

    private fun allowlist(
        packageName: String,
        fingerprint: String,
    ) = PrivilegedBrowsersAllowlist(
        """
        {"apps": [{"type": "android", "info": {"package_name": "$packageName",
          "signatures": [{"build": "release", "cert_fingerprint_sha256": "$fingerprint"}]}}]}
        """.trimIndent(),
    )

    private fun fingerprint(certificate: Signature): String = certificate.toByteArray().sha256().joinToString(":") { "%02X".format(it) }

    private companion object {
        private const val ORIGIN = "https://example.com"
        private const val BROWSER_PACKAGE = "com.android.chrome"
        private const val OTHER_PACKAGE = "com.example.app"
        private const val OTHER_FINGERPRINT =
            "63:0D:CD:29:66:C4:33:66:91:12:54:48:BB:B2:5B:4F:F4:12:A4:9C:73:2D:B2:C8:AB:C1:B8:58:1B:D7:10:DD"
        private const val MALFORMED_ALLOWLIST = """{"apps": {}}"""
    }
}
