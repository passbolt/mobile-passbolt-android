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
import com.google.common.truth.Truth.assertWithMessage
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
    fun `an upper-case rp id is lower-cased and the id as requested is kept beside it`() {
        val options = (parser.parse(creationRequest(rp = """{"id":"Login.Example.COM"}"""), NATIVE_APP) as Parsed).options

        assertThat(options.rpId).isEqualTo("login.example.com")
        assertThat(options.requestedRpId).isEqualTo("Login.Example.COM")
    }

    @Test
    fun `a lower-case rp id is kept as requested`() {
        val options = (parser.parse(creationRequest(rp = """{"id":"example.com"}"""), NATIVE_APP) as Parsed).options

        assertThat(options.rpId).isEqualTo("example.com")
        assertThat(options.requestedRpId).isEqualTo("example.com")
    }

    @Test
    fun `host names the specification allows are accepted as rp id`() {
        listOf(
            "example.com",
            "localhost",
            "a.b",
            "example.co.uk",
            "_dmarc.example.com",
            "xn--bcher-kva.example",
            "exa-mple.c0m",
            "${"a".repeat(63)}.com",
            LONGEST_HOST,
        ).forEach { rpId ->
            val result = parser.parse(creationRequest(rp = """{"id":"$rpId"}"""), NATIVE_APP)

            assertWithMessage(rpId).that((result as? Parsed)?.options?.rpId).isEqualTo(rpId)
        }
    }

    @Test
    fun `an rp id that is not a host name of the specification is malformed`() {
        listOf(
            "192.168.0.1",
            "[::1]",
            "example.com:8443",
            "example.com.",
            ".example.com",
            "example..com",
            "-example.com",
            "example-.com",
            "example.c_m",
            "example.123",
            "example.1com",
            "ex\u00e4mple.com",
            "example.com/login",
            "https://example.com",
            "exam ple.com",
            "${"a".repeat(64)}.com",
            "${LONGEST_HOST}a",
        ).forEach { rpId ->
            assertWithMessage(rpId).that(parser.parse(creationRequest(rp = """{"id":"$rpId"}"""), NATIVE_APP)).isEqualTo(Malformed)
        }
    }

    @Test
    fun `an rp id with a line break is malformed`() {
        listOf("""example.com\n""", """\nexample.com""", """evil\nexample.com""").forEach { rpId ->
            assertWithMessage(rpId).that(parser.parse(creationRequest(rp = """{"id":"$rpId"}"""), NATIVE_APP)).isEqualTo(Malformed)
        }
    }

    @Test
    fun `a letter outside ascii that lower-cases to an ascii letter is not folded into the rp id`() {
        assertThat(parser.parse(creationRequest(rp = """{"id":"example\u212A.com"}"""), NATIVE_APP)).isEqualTo(Malformed)
    }

    @Test
    fun `a browser host used for a missing rp id goes through the same check`() {
        val request = creationRequest(rp = """{"name":"Example"}""")

        assertThat(parser.parse(request, Browser("https://192.168.0.1"))).isEqualTo(Malformed)
        assertThat((parser.parse(request, Browser("https://Login.Example.com")) as Parsed).options.rpId).isEqualTo("login.example.com")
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

    @Test
    fun `a request without the prf extension asks for no prf`() {
        assertThat((parser.parse(creationRequest(), BROWSER) as Parsed).options.prf).isEqualTo(NotRequested)
        assertThat(prfOf("null")).isEqualTo(NotRequested)
        assertThat(prfOf("{}")).isEqualTo(NotRequested)
        assertThat(prfOf("""{"credProps":true}""")).isEqualTo(NotRequested)
        assertThat(prfOf("""{"prf":null}""")).isEqualTo(NotRequested)
    }

    @Test
    fun `an empty prf extension asks for prf without inputs`() {
        val prf = prfOf("""{"prf":{}}""") as Requested

        assertThat(prf.eval).isNull()
        assertThat(prf.evalByCredential).isEmpty()
    }

    @Test
    fun `prf inputs are decoded from base64url, padded or not`() {
        val prf = prfOf("""{"prf":{"eval":{"first":"AAECAw==","second":"BAUG"}}}""") as Requested

        assertThat(prf.eval!!.first).isEqualTo(byteArrayOf(0, 1, 2, 3))
        assertThat(prf.eval!!.second).isEqualTo(byteArrayOf(4, 5, 6))
    }

    @Test
    fun `a prf input may be empty and the second one may be absent`() {
        val empty = prfOf("""{"prf":{"eval":{"first":"","second":""}}}""") as Requested
        val single = prfOf("""{"prf":{"eval":{"first":"AAECAw","second":null}}}""") as Requested

        assertThat(empty.eval!!.first).isEqualTo(ByteArray(0))
        assertThat(empty.eval!!.second).isEqualTo(ByteArray(0))
        assertThat(single.eval!!.second).isNull()
    }

    @Test
    fun `a prf input has no size limit`() {
        val large = ByteArray(100_000) { 7 }

        val prf = prfOf("""{"prf":{"eval":{"first":"${large.toBase64Url()}"}}}""") as Requested

        assertThat(prf.eval!!.first).isEqualTo(large)
    }

    @Test
    fun `evalByCredential in a creation request is not supported`() {
        assertThat(prfOf("""{"prf":{"evalByCredential":{}}}""")).isEqualTo(NotSupported)
        assertThat(prfOf("""{"prf":{"evalByCredential":{"AAECAw":{"first":"AAEC"}}}}""")).isEqualTo(NotSupported)
        assertThat(prfOf("""{"prf":{"eval":{"first":"***"},"evalByCredential":{}}}""")).isEqualTo(NotSupported)
    }

    @Test
    fun `prf inputs that cannot be read are invalid and the rest of the request is still parsed`() {
        val unreadable =
            listOf(
                "true",
                "42",
                "\"AAEC\"",
                "[]",
                """{"eval":"AAEC"}""",
                """{"eval":[]}""",
                """{"eval":{}}""",
                """{"eval":{"second":"AAEC"}}""",
                """{"eval":{"first":null}}""",
                """{"eval":{"first":42}}""",
                """{"eval":{"first":"A"}}""",
                """{"eval":{"first":"***"}}""",
                """{"eval":{"first":"AA+/"}}""",
                """{"eval":{"first":"AAEC","second":"***"}}""",
                """{"eval":{"first":"AAEC","second":42}}""",
                """{"evalByCredential":[]}""",
            )

        unreadable.forEach { prf ->
            val options = (parser.parse(creationRequest(extra = """"extensions":{"prf":$prf}"""), BROWSER) as Parsed).options

            assertThat(options.prf).isEqualTo(Invalid)
            assertThat(options.rpId).isEqualTo("example.com")
        }
    }

    @Test
    fun `extensions that are not an object make the request malformed`() {
        assertThat(parser.parse(creationRequest(extra = """"extensions":true"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(extra = """"extensions":[]"""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `a prfAlreadyHashed member is reported and leaves the prf input as it is`() {
        listOf("true", "{}", "\"yes\"", """{"eval":{"first":"AAEC"}}""").forEach { member ->
            val extensions = """{"prf":{"eval":{"first":"AAECAw"}},"prfAlreadyHashed":$member}"""
            val options = (parser.parse(creationRequest(extra = """"extensions":$extensions"""), BROWSER) as Parsed).options

            assertThat(options.hasPrfAlreadyHashed).isTrue()
            assertThat((options.prf as Requested).eval!!.first).isEqualTo(byteArrayOf(0, 1, 2, 3))
        }
    }

    @Test
    fun `a prfAlreadyHashed member without prf is reported while no prf is asked`() {
        val options = (parser.parse(creationRequest(extra = """"extensions":{"prfAlreadyHashed":true}"""), BROWSER) as Parsed).options

        assertThat(options.hasPrfAlreadyHashed).isTrue()
        assertThat(options.prf).isEqualTo(NotRequested)
    }

    @Test
    fun `an absent, null or false prfAlreadyHashed member is not reported`() {
        listOf("{}", """{"prf":{}}""", """{"prfAlreadyHashed":null}""", """{"prfAlreadyHashed":false}""").forEach { extensions ->
            val options = (parser.parse(creationRequest(extra = """"extensions":$extensions"""), BROWSER) as Parsed).options

            assertThat(options.hasPrfAlreadyHashed).isFalse()
        }
        assertThat((parser.parse(creationRequest(), BROWSER) as Parsed).options.hasPrfAlreadyHashed).isFalse()
    }

    @Test
    fun `a cross-platform authenticator attachment is reported and any other value is not`() {
        val crossPlatform = creationRequest(extra = """"authenticatorSelection":{"authenticatorAttachment":"cross-platform"}""")

        assertThat((parser.parse(crossPlatform, BROWSER) as Parsed).options.isCrossPlatformAuthenticatorRequired).isTrue()
        listOf(
            """{"authenticatorAttachment":"platform"}""",
            """{"authenticatorAttachment":"Cross-Platform"}""",
            """{"authenticatorAttachment":null}""",
            """{"residentKey":"required","userVerification":"required"}""",
            "{}",
            "null",
        ).forEach { selection ->
            val options = (parser.parse(creationRequest(extra = """"authenticatorSelection":$selection"""), BROWSER) as Parsed).options

            assertWithMessage(selection).that(options.isCrossPlatformAuthenticatorRequired).isFalse()
        }
        assertThat((parser.parse(creationRequest(), BROWSER) as Parsed).options.isCrossPlatformAuthenticatorRequired).isFalse()
    }

    @Test
    fun `an authenticatorSelection that is not an object makes the request malformed`() {
        assertThat(parser.parse(creationRequest(extra = """"authenticatorSelection":true"""), BROWSER)).isEqualTo(Malformed)
        assertThat(parser.parse(creationRequest(extra = """"authenticatorSelection":[]"""), BROWSER)).isEqualTo(Malformed)
    }

    @Test
    fun `a required large blob is reported and any other large blob input is not`() {
        val required = creationRequest(extra = """"extensions":{"largeBlob":{"support":"required"},"prf":{}}""")
        val options = (parser.parse(required, BROWSER) as Parsed).options

        assertThat(options.isLargeBlobRequired).isTrue()
        assertThat(options.prf).isInstanceOf(Requested::class.java)
        listOf(
            """{"largeBlob":{"support":"preferred"}}""",
            """{"largeBlob":{"support":"REQUIRED"}}""",
            """{"largeBlob":{"support":true}}""",
            """{"largeBlob":{}}""",
            """{"largeBlob":"required"}""",
            """{"largeBlob":null}""",
            "{}",
        ).forEach { extensions ->
            val parsed = (parser.parse(creationRequest(extra = """"extensions":$extensions"""), BROWSER) as Parsed).options

            assertWithMessage(extensions).that(parsed.isLargeBlobRequired).isFalse()
        }
        assertThat((parser.parse(creationRequest(), BROWSER) as Parsed).options.isLargeBlobRequired).isFalse()
    }

    private fun prfOf(extensions: String): PasskeyPrfRequest =
        (parser.parse(creationRequest(extra = """"extensions":$extensions"""), BROWSER) as Parsed).options.prf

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

    private companion object {
        private val LONGEST_HOST = "${"a".repeat(63)}.".repeat(3) + "a".repeat(61)
    }
}
