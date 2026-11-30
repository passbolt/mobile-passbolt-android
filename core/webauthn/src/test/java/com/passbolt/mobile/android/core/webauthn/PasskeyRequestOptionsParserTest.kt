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
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.Invalid
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.NotRequested
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.NotSupported
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.Requested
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

    @Test
    fun `a request without the prf extension asks for no prf`() {
        assertThat(prfOf()).isEqualTo(NotRequested)
        assertThat(prfOf(extensions = "null")).isEqualTo(NotRequested)
        assertThat(prfOf(extensions = "{}")).isEqualTo(NotRequested)
        assertThat(prfOf(extensions = """{"prf":null}""")).isEqualTo(NotRequested)
    }

    @Test
    fun `an empty prf extension asks for prf without inputs`() {
        val prf = prfOf(extensions = """{"prf":{}}""") as Requested

        assertThat(prf.valuesFor("AAECAw")).isNull()
    }

    @Test
    fun `eval is the input of any passkey`() {
        val prf = prfOf(extensions = """{"prf":{"eval":{"first":"AAECAw==","second":"BAUG"}}}""") as Requested

        assertThat(prf.valuesFor("AAECAw")!!.first).isEqualTo(byteArrayOf(0, 1, 2, 3))
        assertThat(prf.valuesFor("BAUG")!!.second).isEqualTo(byteArrayOf(4, 5, 6))
    }

    @Test
    fun `an evalByCredential entry wins over eval for its passkey, padded keys included`() {
        val prf =
            prfOf(
                allowCredentials = TWO_ALLOWED_CREDENTIALS,
                extensions = """{"prf":{"eval":{"first":"AQ"},"evalByCredential":{"AAECAw==":{"first":"Ag","second":"Aw"}}}}""",
            ) as Requested

        assertThat(prf.valuesFor("AAECAw")!!.first).isEqualTo(byteArrayOf(2))
        assertThat(prf.valuesFor("AAECAw")!!.second).isEqualTo(byteArrayOf(3))
        assertThat(prf.valuesFor("BAUG")!!.first).isEqualTo(byteArrayOf(1))
        assertThat(prf.valuesFor("BAUG")!!.second).isNull()
    }

    @Test
    fun `without eval a passkey that has no evalByCredential entry has no input`() {
        val prf =
            prfOf(
                allowCredentials = TWO_ALLOWED_CREDENTIALS,
                extensions = """{"prf":{"evalByCredential":{"AAECAw":{"first":"Ag"}}}}""",
            ) as Requested

        assertThat(prf.valuesFor("AAECAw")!!.first).isEqualTo(byteArrayOf(2))
        assertThat(prf.valuesFor("BAUG")).isNull()
    }

    @Test
    fun `a prf input may be empty and has no size limit`() {
        val large = ByteArray(100_000) { 7 }

        val empty = prfOf(extensions = """{"prf":{"eval":{"first":""}}}""") as Requested
        val long = prfOf(extensions = """{"prf":{"eval":{"first":"${large.toBase64Url()}"}}}""") as Requested

        assertThat(empty.valuesFor("AAECAw")!!.first).isEqualTo(ByteArray(0))
        assertThat(long.valuesFor("AAECAw")!!.first).isEqualTo(large)
    }

    @Test
    fun `evalByCredential without allowed credentials is not supported`() {
        val extensions = """{"prf":{"evalByCredential":{"AAECAw":{"first":"Ag"}}}}"""

        assertThat(prfOf(extensions = extensions)).isEqualTo(NotSupported)
        assertThat(prfOf(allowCredentials = "[]", extensions = extensions)).isEqualTo(NotSupported)
        assertThat(prfOf(extensions = """{"prf":{"evalByCredential":{"***":{"first":"***"}}}}""")).isEqualTo(NotSupported)
    }

    @Test
    fun `an empty evalByCredential is accepted without allowed credentials`() {
        val prf = prfOf(extensions = """{"prf":{"eval":{"first":"AQ"},"evalByCredential":{}}}""") as Requested

        assertThat(prf.evalByCredential).isEmpty()
        assertThat(prf.valuesFor("AAECAw")!!.first).isEqualTo(byteArrayOf(1))
    }

    @Test
    fun `an evalByCredential key that is empty, not base64url or not an allowed credential is invalid`() {
        listOf("", "A", "***", "AA+/", "BAUH").forEach { key ->
            val extensions = """{"prf":{"eval":{"first":"AQ"},"evalByCredential":{"$key":{"first":"Ag"}}}}"""

            assertThat(prfOf(allowCredentials = TWO_ALLOWED_CREDENTIALS, extensions = extensions)).isEqualTo(Invalid)
        }
    }

    @Test
    fun `one invalid evalByCredential entry makes the whole prf input invalid`() {
        val extensions = """{"prf":{"evalByCredential":{"AAECAw":{"first":"Ag"},"BAUG":{"first":"***"}}}}"""

        assertThat(prfOf(allowCredentials = TWO_ALLOWED_CREDENTIALS, extensions = extensions)).isEqualTo(Invalid)
    }

    @Test
    fun `the same credential named twice in evalByCredential is invalid`() {
        val extensions = """{"prf":{"evalByCredential":{"AAECAw":{"first":"Ag"},"AAECAw==":{"first":"Aw"}}}}"""

        assertThat(prfOf(allowCredentials = TWO_ALLOWED_CREDENTIALS, extensions = extensions)).isEqualTo(Invalid)
    }

    @Test
    fun `prf inputs that cannot be read are invalid and the rest of the request is still parsed`() {
        val unreadable =
            listOf(
                "true",
                "\"AAEC\"",
                "[]",
                """{"eval":{}}""",
                """{"eval":{"first":42}}""",
                """{"eval":{"first":"***"}}""",
                """{"eval":{"first":"AAEC","second":"***"}}""",
                """{"evalByCredential":[]}""",
                """{"evalByCredential":{"AAECAw":{}}}""",
                """{"evalByCredential":{"AAECAw":"Ag"}}""",
            )

        unreadable.forEach { prf ->
            val request = requestOptions(allowCredentials = TWO_ALLOWED_CREDENTIALS, extra = """"extensions":{"prf":$prf}""")
            val options = (parser.parse(request, BROWSER) as Parsed).options

            assertThat(options.prf).isEqualTo(Invalid)
            assertThat(options.allowedCredentialIds).containsExactly("AAECAw", "BAUG").inOrder()
        }
    }

    @Test
    fun `a prfAlreadyHashed member is reported and leaves the prf input as it is`() {
        listOf("true", "{}", "\"yes\"", """{"eval":{"first":"AAEC"}}""").forEach { member ->
            val extensions = """{"prf":{"eval":{"first":"AAECAw"}},"prfAlreadyHashed":$member}"""
            val options = (parser.parse(requestOptions(extra = """"extensions":$extensions"""), BROWSER) as Parsed).options

            assertThat(options.hasPrfAlreadyHashed).isTrue()
            assertThat((options.prf as Requested).valuesFor("AAECAw")!!.first).isEqualTo(byteArrayOf(0, 1, 2, 3))
        }
    }

    @Test
    fun `a prfAlreadyHashed member without prf is reported while no prf is asked`() {
        val options = (parser.parse(requestOptions(extra = """"extensions":{"prfAlreadyHashed":true}"""), BROWSER) as Parsed).options

        assertThat(options.hasPrfAlreadyHashed).isTrue()
        assertThat(options.prf).isEqualTo(NotRequested)
    }

    @Test
    fun `an absent, null or false prfAlreadyHashed member is not reported`() {
        listOf("{}", """{"prf":{}}""", """{"prfAlreadyHashed":null}""", """{"prfAlreadyHashed":false}""").forEach { extensions ->
            val options = (parser.parse(requestOptions(extra = """"extensions":$extensions"""), BROWSER) as Parsed).options

            assertThat(options.hasPrfAlreadyHashed).isFalse()
        }
        assertThat((parser.parse(requestOptions(), BROWSER) as Parsed).options.hasPrfAlreadyHashed).isFalse()
    }

    private fun prfOf(
        allowCredentials: String? = null,
        extensions: String? = null,
    ): PasskeyPrfRequest {
        val request = requestOptions(allowCredentials = allowCredentials, extra = extensions?.let { """"extensions":$it""" })
        return (parser.parse(request, BROWSER) as Parsed).options.prf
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

    private companion object {
        private const val TWO_ALLOWED_CREDENTIALS = """[{"id":"AAECAw"},{"id":"BAUG"}]"""
    }
}
