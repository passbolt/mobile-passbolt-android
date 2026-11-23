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

import androidx.credentials.provider.CallingAppInfo
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.core.webauthn.sha256
import timber.log.Timber

internal class CallerIdentityResolver(
    private val privilegedBrowsersAllowlist: PrivilegedBrowsersAllowlist,
) {
    fun resolve(callingAppInfo: CallingAppInfo): CallerIdentity? {
        val signingCertificateHashes =
            callingAppInfo.signingInfoCompat.apkContentsSigners.map { it.toByteArray().sha256() }
        if (signingCertificateHashes.isEmpty()) {
            Timber.w("[CredMan] Caller has no signing certificate and cannot be identified")
            return null
        }
        val nativeApp =
            NativeApp.fromSigningCertificateHash(callingAppInfo.packageName, signingCertificateHashes.first())
        val caller =
            if (callingAppInfo.isOriginPopulated()) {
                privilegedBrowser(callingAppInfo) ?: nativeApp
            } else {
                nativeApp
            }
        Timber.d("[CredMan] Caller resolved as %s", category(caller))
        return CallerIdentity(
            caller = caller,
            signingCertificateFingerprints = signingCertificateHashes.map(::fingerprint),
        )
    }

    private fun privilegedBrowser(callingAppInfo: CallingAppInfo): Browser? =
        try {
            callingAppInfo.getOrigin(privilegedBrowsersAllowlist.json)?.let { Browser(it) }
        } catch (_: IllegalStateException) {
            Timber.w("[CredMan] Origin set by a caller outside the privileged browser list, treated as a native app")
            null
        } catch (exception: IllegalArgumentException) {
            Timber.e(exception, "[CredMan] Privileged browser list is malformed, caller treated as a native app")
            null
        }

    private fun category(caller: WebAuthnCaller): String =
        when (caller) {
            is Browser -> "a privileged browser"
            is NativeApp -> "a native app"
        }

    private fun fingerprint(signingCertificateHash: ByteArray): String =
        signingCertificateHash.joinToString(FINGERPRINT_SEPARATOR) { "%02X".format(it) }

    private companion object {
        private const val FINGERPRINT_SEPARATOR = ":"
    }
}
