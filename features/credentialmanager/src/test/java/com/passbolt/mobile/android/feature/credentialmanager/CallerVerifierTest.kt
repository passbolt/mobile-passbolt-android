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
import com.passbolt.mobile.android.assetlinks.AssetLinksRepository
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.MATCHED
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.MISMATCH
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.NO_STATEMENT
import com.passbolt.mobile.android.assetlinks.AssetLinksVerdict.UNREACHABLE
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.verifyNoInteractions

class CallerVerifierTest {
    private val assetLinksRepository = mock<AssetLinksRepository>()
    private val verifier = CallerVerifier(assetLinksRepository)

    private val browser = CallerIdentity(Browser("https://login.example.com"), listOf(FINGERPRINT))
    private val nativeApp = CallerIdentity(NativeApp(NATIVE_PACKAGE, APK_KEY_HASH), listOf(FINGERPRINT, OTHER_FINGERPRINT))

    @Test
    fun `a privileged browser is allowed for any relying party without an asset links check`() =
        runTest {
            assertThat(verifier.isAllowed(RELYING_PARTY_ID, browser)).isTrue()
            assertThat(verifier.isAllowed("related-origin.net", browser)).isTrue()
            verifyNoInteractions(assetLinksRepository)
        }

    @Test
    fun `a native app is allowed on a matched verdict for its package and every signing certificate`() =
        runTest {
            assetLinksRepository.stub {
                onBlocking { verify(RELYING_PARTY_ID, NATIVE_PACKAGE, listOf(FINGERPRINT, OTHER_FINGERPRINT)) } doReturn MATCHED
            }

            assertThat(verifier.isAllowed(RELYING_PARTY_ID, nativeApp)).isTrue()
        }

    @Test
    fun `a native app is refused on any other verdict`() =
        runTest {
            listOf(NO_STATEMENT, MISMATCH, UNREACHABLE).forEach { verdict ->
                assetLinksRepository.stub { onBlocking { verify(any(), any(), any()) } doReturn verdict }

                assertThat(verifier.isAllowed(RELYING_PARTY_ID, nativeApp)).isFalse()
            }
        }

    private companion object {
        private const val RELYING_PARTY_ID = "example.com"
        private const val NATIVE_PACKAGE = "com.example.app"
        private const val APK_KEY_HASH = "FG3lg8VzBlDY7rmVLzT8ZBagg0LmHb6oigSWsj_PROU"
        private const val FINGERPRINT =
            "14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"
        private const val OTHER_FINGERPRINT =
            "00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF:00:11:22:33:44:55:66:77:88:99:AA:BB:CC:DD:EE:FF"
    }
}
