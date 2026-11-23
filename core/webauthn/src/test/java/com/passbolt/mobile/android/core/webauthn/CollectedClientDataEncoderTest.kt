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
import com.passbolt.mobile.android.core.webauthn.TestVectors.BROWSER
import com.passbolt.mobile.android.core.webauthn.TestVectors.CHALLENGE
import com.passbolt.mobile.android.core.webauthn.TestVectors.CHALLENGE_PADDED
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_APP
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_ORIGIN
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject

class CollectedClientDataEncoderTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val encoder: CollectedClientDataEncoder by inject()

    @Test
    fun `registration client data for a browser has the create type, the origin, crossOrigin false and no package`() {
        val clientData = encoder.forRegistration(CHALLENGE_PADDED, BROWSER)

        assertThat(String(clientData, Charsets.UTF_8))
            .isEqualTo("""{"type":"webauthn.create","challenge":"AAECAw","origin":"https://example.com","crossOrigin":false}""")
    }

    @Test
    fun `assertion client data for a native app carries the apk key hash origin and the package name`() {
        val clientData = encoder.forAssertion(CHALLENGE, NATIVE_APP)

        assertThat(String(clientData, Charsets.UTF_8))
            .isEqualTo(
                """{"type":"webauthn.get","challenge":"AAECAw","origin":"$NATIVE_ORIGIN",""" +
                    """"crossOrigin":false,"androidPackageName":"com.example.app"}""",
            )
    }

    @Test
    fun `the challenge is re-encoded as unpadded base64url`() {
        val padded = String(encoder.forAssertion("AAECAw==", BROWSER), Charsets.UTF_8)
        val unpadded = String(encoder.forAssertion("AAECAw", BROWSER), Charsets.UTF_8)

        assertThat(padded).isEqualTo(unpadded)
        assertThat(padded).contains(""""challenge":"AAECAw"""")
    }

    @Test
    fun `a package name is never written for a browser`() {
        val registration = String(encoder.forRegistration(CHALLENGE, BROWSER), Charsets.UTF_8)
        val assertion = String(encoder.forAssertion(CHALLENGE, BROWSER), Charsets.UTF_8)

        assertThat(registration).doesNotContain("androidPackageName")
        assertThat(assertion).doesNotContain("androidPackageName")
    }

    @Test
    fun `an origin with characters that need escaping is written as valid JSON`() {
        val clientData = String(encoder.forRegistration(CHALLENGE, WebAuthnCaller.Browser("""https://ex"ample.com""")), Charsets.UTF_8)

        assertThat(clientData).contains(""""origin":"https://ex\"ample.com"""")
    }
}
