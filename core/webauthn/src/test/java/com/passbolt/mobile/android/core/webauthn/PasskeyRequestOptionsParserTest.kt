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
import com.passbolt.mobile.android.core.webauthn.ParseResult.Malformed
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.ParseResult.RelyingPartyIdMissing
import com.passbolt.mobile.android.core.webauthn.TestVectors.BROWSER
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_APP
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject

class PasskeyRequestOptionsParserTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val parser: PasskeyRequestOptionsParser by inject()

    @Test
    fun `a complete request is parsed with ids normalised to unpadded base64url`() {
        val result =
            parser.parse(
                requestOptions(
                    challenge = "\"AAECAw==\"",
                    allowCredentials = """[{"type":"public-key","id":"AAECAw=="},{"type":"public-key","id":"BAUG"}]""",
                ),
                NATIVE_APP,
            )
        val options = (result as Parsed).options

        assertThat(options.rpId).isEqualTo("example.com")
        assertThat(options.challenge).isEqualTo("AAECAw")
        assertThat(options.allowedCredentialIds).containsExactly("AAECAw", "BAUG").inOrder()
    }

    @Test
    fun `absent or empty allowCredentials give no allowed ids`() {
        assertThat((parser.parse(requestOptions(allowCredentials = null), BROWSER) as Parsed).options.allowedCredentialIds).isEmpty()
        assertThat((parser.parse(requestOptions(allowCredentials = "[]"), BROWSER) as Parsed).options.allowedCredentialIds).isEmpty()
    }

    @Test
    fun `a missing rpId falls back to the browser host`() {
        assertThat((parser.parse(requestOptions(rpId = null), BROWSER) as Parsed).options.rpId).isEqualTo("example.com")
        assertThat((parser.parse(requestOptions(rpId = "null"), BROWSER) as Parsed).options.rpId).isEqualTo("example.com")
    }

    @Test
    fun `a missing rpId is refused for a native app and for a browser without a host`() {
        assertThat(parser.parse(requestOptions(rpId = null), NATIVE_APP)).isEqualTo(RelyingPartyIdMissing)
        assertThat(parser.parse(requestOptions(rpId = null), Browser("nonsense"))).isEqualTo(RelyingPartyIdMissing)
    }

    @Test
    fun `a present rpId wins over the browser host`() {
        assertThat((parser.parse(requestOptions(rpId = "\"login.example.com\""), BROWSER) as Parsed).options.rpId)
            .isEqualTo("login.example.com")
    }

    @Test
    fun `invalid members are malformed`() {
        assertThat(parser.parse(requestOptions(rpId = "\"\""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(requestOptions(rpId = "42"), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(requestOptions(challenge = null), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(requestOptions(challenge = "\"\""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(requestOptions(challenge = "\"***\""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(requestOptions(allowCredentials = "\"AAECAw\""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(requestOptions(allowCredentials = """[{"id":"***"}]"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(requestOptions(allowCredentials = """[{"type":"public-key"}]"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(requestOptions(allowCredentials = """["AAECAw"]"""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `an allowed credential id is at most 1023 bytes`() {
        val limit = ByteArray(1023) { 3 }.toBase64Url()
        val aboveLimit = ByteArray(1024) { 3 }.toBase64Url()

        val accepted = (parser.parse(requestOptions(allowCredentials = """[{"id":"$limit"}]"""), BROWSER) as Parsed).options

        assertThat(accepted.allowedCredentialIds).containsExactly(limit)
        assertThat(parser.parse(requestOptions(allowCredentials = """[{"id":"$aboveLimit"}]"""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `malformed json is refused and never throws`() {
        val malformed =
            listOf(
                "",
                "{",
                "not json",
                "[]",
                "null",
                "42",
                """{"rpId":"example.com","challenge":"AAECAw"} trailing""",
                """{rpId:'example.com',challenge:'AAECAw'}""",
                "[".repeat(10_000),
            )

        malformed.forEach { requestJson ->
            assertThat(parser.parse(requestJson, BROWSER)).isEqualTo(Malformed)
            assertThat(parser.parse(requestJson, NATIVE_APP)).isEqualTo(Malformed)
        }
    }

    @Test
    fun `unknown members are ignored`() {
        val result =
            parser.parse(requestOptions(extra = """"userVerification":"required","timeout":60000,"extensions":{"prf":{}}"""), BROWSER)
        val options = (result as Parsed).options

        assertThat(options.rpId).isEqualTo("example.com")
    }

    private fun requestOptions(
        rpId: String? = "\"example.com\"",
        challenge: String? = "\"AAECAw\"",
        allowCredentials: String? = null,
        extra: String? = null,
    ): String =
        listOfNotNull(
            rpId?.let { """"rpId":$it""" },
            challenge?.let { """"challenge":$it""" },
            allowCredentials?.let { """"allowCredentials":$it""" },
            extra,
        ).joinToString(",", "{", "}")
}
