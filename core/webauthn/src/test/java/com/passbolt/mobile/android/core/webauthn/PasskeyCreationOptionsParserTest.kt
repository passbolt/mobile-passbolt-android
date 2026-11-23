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

class PasskeyCreationOptionsParserTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val parser: PasskeyCreationOptionsParser by inject()

    @Test
    fun `a complete request is parsed with ids normalised to unpadded base64url`() {
        val result =
            parser.parse(
                creationRequest(
                    user = """{"id":"AAECAw==","name":"alice","displayName":"Alice"}""",
                    challenge = "\"BAUGBw==\"",
                    pubKeyCredParams = """[{"type":"public-key","alg":-257},{"type":"public-key","alg":-7}]""",
                    excludeCredentials = """[{"type":"public-key","id":"CAkKCw=="},{"type":"public-key","id":"DA0O"}]""",
                ),
                NATIVE_APP,
            )
        val options = (result as Parsed).options

        assertThat(options.rpId).isEqualTo("example.com")
        assertThat(options.rpName).isEqualTo("Example")
        assertThat(options.userHandle).isEqualTo("AAECAw")
        assertThat(options.userName).isEqualTo("alice")
        assertThat(options.userDisplayName).isEqualTo("Alice")
        assertThat(options.challenge).isEqualTo("BAUGBw")
        assertThat(options.algorithms).containsExactly(-257, -7).inOrder()
        assertThat(options.excludedCredentialIds).containsExactly("CAkKCw", "DA0O").inOrder()
        assertThat(options.acceptsEs256()).isTrue()
    }

    @Test
    fun `optional names are null when absent`() {
        val result = parser.parse(creationRequest(rp = """{"id":"example.com"}""", user = """{"id":"AAECAw"}"""), BROWSER)
        val options = (result as Parsed).options

        assertThat(options.rpName).isNull()
        assertThat(options.userName).isNull()
        assertThat(options.userDisplayName).isNull()
        assertThat(options.excludedCredentialIds).isEmpty()
    }

    @Test
    fun `a missing rp id falls back to the browser host`() {
        val options = (parser.parse(creationRequest(rp = """{"name":"Example"}"""), BROWSER) as Parsed).options

        assertThat(options.rpId).isEqualTo("example.com")
    }

    @Test
    fun `a null rp id falls back to the browser host`() {
        val options = (parser.parse(creationRequest(rp = """{"id":null}"""), BROWSER) as Parsed).options

        assertThat(options.rpId).isEqualTo("example.com")
    }

    @Test
    fun `a missing rp id is refused for a native app`() {
        assertThat(parser.parse(creationRequest(rp = """{"name":"Example"}"""), NATIVE_APP)).isEqualTo(RelyingPartyIdMissing)
    }

    @Test
    fun `a missing rp id is refused for a browser whose origin has no host`() {
        assertThat(parser.parse(creationRequest(rp = """{"name":"Example"}"""), Browser("nonsense"))).isEqualTo(RelyingPartyIdMissing)
    }

    @Test
    fun `a blank rp id is malformed, not missing`() {
        assertThat(parser.parse(creationRequest(rp = """{"id":"  "}"""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `a missing or invalid user id is refused`() {
        assertThat(parser.parse(creationRequest(user = """{"name":"alice"}"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(user = """{"id":null}"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(user = """{"id":""}"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(user = """{"id":"not base64!"}"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(user = """{"id":5}"""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `a user id is at most 64 bytes`() {
        val sixtyFourBytes = ByteArray(64) { 1 }.toBase64Url()
        val sixtyFiveBytes = ByteArray(65) { 1 }.toBase64Url()

        val accepted = (parser.parse(creationRequest(user = """{"id":"$sixtyFourBytes"}"""), BROWSER) as Parsed).options

        assertThat(accepted.userHandle).isEqualTo(sixtyFourBytes)
        assertThat(parser.parse(creationRequest(user = """{"id":"$sixtyFiveBytes"}"""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `a challenge is at most 4096 bytes`() {
        val limit = ByteArray(4096) { 2 }.toBase64Url()
        val aboveLimit = ByteArray(4097) { 2 }.toBase64Url()

        assertThat((parser.parse(creationRequest(challenge = "\"$limit\""), BROWSER) as Parsed).options.challenge).isEqualTo(limit)
        assertThat(parser.parse(creationRequest(challenge = "\"$aboveLimit\""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `an excluded credential id is at most 1023 bytes`() {
        val limit = ByteArray(1023) { 3 }.toBase64Url()
        val aboveLimit = ByteArray(1024) { 3 }.toBase64Url()

        val accepted = (parser.parse(creationRequest(excludeCredentials = """[{"id":"$limit"}]"""), BROWSER) as Parsed).options

        assertThat(accepted.excludedCredentialIds).containsExactly(limit)
        assertThat(parser.parse(creationRequest(excludeCredentials = """[{"id":"$aboveLimit"}]"""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `empty or absent pubKeyCredParams accept ES256`() {
        assertThat((parser.parse(creationRequest(pubKeyCredParams = "[]"), BROWSER) as Parsed).options.acceptsEs256()).isTrue()
        assertThat((parser.parse(creationRequest(pubKeyCredParams = null), BROWSER) as Parsed).options.acceptsEs256()).isTrue()
    }

    @Test
    fun `pubKeyCredParams without ES256 do not accept it`() {
        val result = parser.parse(creationRequest(pubKeyCredParams = """[{"type":"public-key","alg":-257}]"""), BROWSER)
        val options = (result as Parsed).options

        assertThat(options.algorithms).containsExactly(-257)
        assertThat(options.acceptsEs256()).isFalse()
    }

    @Test
    fun `a quoted alg is read as its number`() {
        val result = parser.parse(creationRequest(pubKeyCredParams = """[{"alg":"-7"}]"""), BROWSER)

        assertThat((result as Parsed).options.algorithms).containsExactly(-7)
    }

    @Test
    fun `pubKeyCredParams entries without an integer alg are malformed`() {
        assertThat(parser.parse(creationRequest(pubKeyCredParams = """[{"type":"public-key"}]"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(pubKeyCredParams = """[{"alg":7.5}]"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(pubKeyCredParams = """{"alg":-7}"""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `excludeCredentials ids are accepted padded and unpadded and refused when invalid`() {
        val result =
            parser.parse(
                creationRequest(excludeCredentials = """[{"type":"public-key","id":"AAECAw=="},{"type":"public-key","id":"BAUG"}]"""),
                BROWSER,
            )
        val options = (result as Parsed).options

        assertThat(options.excludedCredentialIds).containsExactly("AAECAw", "BAUG").inOrder()
        assertThat(parser.parse(creationRequest(excludeCredentials = """[{"id":"***"}]"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(excludeCredentials = """[{"type":"public-key"}]"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(excludeCredentials = """["AAECAw"]"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(excludeCredentials = "\"AAECAw\""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `a challenge is required, must be base64url and is normalised`() {
        val options = (parser.parse(creationRequest(challenge = "\"AAECAw==\""), BROWSER) as Parsed).options

        assertThat(options.challenge).isEqualTo("AAECAw")
        assertThat(parser.parse(creationRequest(challenge = null), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(challenge = "\"\""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(challenge = "\"A\""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(challenge = "42"), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `malformed json is refused and never throws`() {
        val malformed =
            listOf(
                "",
                " ",
                "{",
                "not json",
                "[]",
                "null",
                "42",
                "\"text\"",
                """{"rp":{"id":"example.com"},"user":{"id":"AAECAw"},"challenge":"AAECAw"} trailing""",
                """{rp:{id:'example.com'},user:{id:'AAECAw'},challenge:'AAECAw'}""",
                """{"rp":"example.com","user":{"id":"AAECAw"},"challenge":"AAECAw"}""",
                """{"user":{"id":"AAECAw"},"challenge":"AAECAw"}""",
                """{"rp":{"id":"example.com"},"challenge":"AAECAw"}""",
                """{"rp":{"id":5},"user":{"id":"AAECAw"},"challenge":"AAECAw"}""",
                """{"rp":{"id":"example.com","name":["Example"]},"user":{"id":"AAECAw"},"challenge":"AAECAw"}""",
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
            parser.parse(
                creationRequest(
                    extra =
                        """"authenticatorSelection":{"residentKey":"required"},"attestation":"none",""" +
                            """"extensions":{"credProps":true}""",
                ),
                BROWSER,
            )
        val options = (result as Parsed).options

        assertThat(options.rpId).isEqualTo("example.com")
    }

    private fun creationRequest(
        rp: String? = """{"id":"example.com","name":"Example"}""",
        user: String? = """{"id":"dXNlci0x","name":"alice","displayName":"Alice"}""",
        challenge: String? = "\"AAECAw\"",
        pubKeyCredParams: String? = """[{"type":"public-key","alg":-7}]""",
        excludeCredentials: String? = null,
        extra: String? = null,
    ): String =
        listOfNotNull(
            rp?.let { """"rp":$it""" },
            user?.let { """"user":$it""" },
            challenge?.let { """"challenge":$it""" },
            pubKeyCredParams?.let { """"pubKeyCredParams":$it""" },
            excludeCredentials?.let { """"excludeCredentials":$it""" },
            extra,
        ).joinToString(",", "{", "}")
}
