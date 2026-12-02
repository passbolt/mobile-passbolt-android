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
import com.google.common.truth.Truth.assertWithMessage
import com.passbolt.mobile.android.common.urimatcher.PublicSuffixChecker
import com.passbolt.mobile.android.core.webauthn.PasskeyCreationOptionsParser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.core.webauthn.webAuthnModule
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.Accepted
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.AlgorithmNotSupported
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.CrossPlatformAuthenticatorRequired
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.LargeBlobRequired
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.Malformed
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIdIsPublicSuffix
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIdMissing
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIsOwnServer
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class PasskeyCreationRequestCheckerTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnModule)
        }

    private val ownServerMatcher = mock<OwnServerMatcher>()
    private val lookedUpHosts = mutableListOf<String>()

    private val checker by lazy {
        checkerWith { host ->
            lookedUpHosts += host
            host in LISTED_SUFFIXES || '.' !in host
        }
    }

    private fun checkerWith(publicSuffixChecker: PublicSuffixChecker) =
        PasskeyCreationRequestChecker(get<PasskeyCreationOptionsParser>(), publicSuffixChecker, ownServerMatcher)

    @Test
    fun `a request for a host under a public suffix is accepted with its parsed options`() {
        listOf("example.com", "login.example.co.uk", "project.github.io").forEach { rpId ->
            val check = checker.check(creationRequest(rpId), NATIVE_APP)

            assertWithMessage(rpId).that((check as? Accepted)?.options?.rpId).isEqualTo(rpId)
        }
    }

    @Test
    fun `a relying party id that is a public suffix is refused`() {
        listOf("com", "co.uk", "github.io", "intranet").forEach { rpId ->
            assertWithMessage(rpId).that(checker.check(creationRequest(rpId), NATIVE_APP)).isEqualTo(RelyingPartyIdIsPublicSuffix)
        }
    }

    @Test
    fun `the list is consulted with the lower-cased relying party id`() {
        assertThat(checker.check(creationRequest("GitHub.IO"), NATIVE_APP)).isEqualTo(RelyingPartyIdIsPublicSuffix)
        assertThat(lookedUpHosts).containsExactly("github.io")
    }

    @Test
    fun `localhost is accepted and never looked up, although the list treats a single label as a suffix`() {
        val check = checker.check(creationRequest("localhost"), NATIVE_APP)

        assertThat((check as? Accepted)?.options?.rpId).isEqualTo("localhost")
        assertThat(lookedUpHosts).isEmpty()
    }

    @Test
    fun `a browser host used for a missing relying party id is checked against the list too`() {
        assertThat(checker.check(CREATION_REQUEST_WITHOUT_RP_ID, Browser("https://github.io"))).isEqualTo(RelyingPartyIdIsPublicSuffix)
        assertThat(checker.check(CREATION_REQUEST_WITHOUT_RP_ID, Browser("https://project.github.io"))).isInstanceOf(Accepted::class.java)
    }

    @Test
    fun `a request that cannot be parsed is malformed and the list is not consulted`() {
        assertThat(checker.check("{", NATIVE_APP)).isEqualTo(Malformed)
        assertThat(checker.check(creationRequest("192.168.0.1"), NATIVE_APP)).isEqualTo(Malformed)
        assertThat(lookedUpHosts).isEmpty()
    }

    @Test
    fun `a native app request without a relying party id is reported as missing it`() {
        assertThat(checker.check(CREATION_REQUEST_WITHOUT_RP_ID, NATIVE_APP)).isEqualTo(RelyingPartyIdMissing)
        assertThat(lookedUpHosts).isEmpty()
    }

    @Test
    fun `a lookup that fails is treated as a public suffix`() {
        val failingLookup = checkerWith { throw IllegalArgumentException("unexpected host") }

        assertThat(failingLookup.check(creationRequest("example.com"), NATIVE_APP)).isEqualTo(RelyingPartyIdIsPublicSuffix)
    }

    @Test
    fun `a request that accepts no ES256 algorithm is refused and the own server is not looked at`() {
        val check = checker.check(creationRequest("example.com", algorithms = listOf(RS256, EDDSA)), NATIVE_APP)

        assertThat(check).isEqualTo(AlgorithmNotSupported)
        verifyNoInteractions(ownServerMatcher)
    }

    @Test
    fun `a request with ES256 among its algorithms or with no algorithm at all is accepted`() {
        assertThat(checker.check(creationRequest("example.com", algorithms = listOf(RS256, ES256)), NATIVE_APP))
            .isInstanceOf(Accepted::class.java)
        assertThat(checker.check(creationRequest("example.com", algorithms = emptyList()), NATIVE_APP))
            .isInstanceOf(Accepted::class.java)
    }

    @Test
    fun `a request for a cross-platform authenticator is refused and the own server is not looked at`() {
        val request = creationRequest("example.com", extra = ""","authenticatorSelection":{"authenticatorAttachment":"cross-platform"}""")

        assertThat(checker.check(request, NATIVE_APP)).isEqualTo(CrossPlatformAuthenticatorRequired)
        verifyNoInteractions(ownServerMatcher)
    }

    @Test
    fun `a request that requires a large blob is refused and the own server is not looked at`() {
        val request = creationRequest("example.com", extra = ""","extensions":{"largeBlob":{"support":"required"}}""")

        assertThat(checker.check(request, NATIVE_APP)).isEqualTo(LargeBlobRequired)
        verifyNoInteractions(ownServerMatcher)
    }

    @Test
    fun `a request for a platform authenticator or with a preferred large blob is accepted`() {
        listOf(
            ""","authenticatorSelection":{"authenticatorAttachment":"platform"}""",
            ""","authenticatorSelection":{"residentKey":"required"}""",
            ""","extensions":{"largeBlob":{"support":"preferred"}}""",
        ).forEach { extra ->
            assertWithMessage(extra)
                .that(checker.check(creationRequest("example.com", extra = extra), NATIVE_APP))
                .isInstanceOf(Accepted::class.java)
        }
    }

    @Test
    fun `a missing ES256 algorithm is reported before the cross-platform authenticator and the large blob`() {
        val extra =
            ""","authenticatorSelection":{"authenticatorAttachment":"cross-platform"}""" +
                ""","extensions":{"largeBlob":{"support":"required"}}"""

        assertThat(checker.check(creationRequest("example.com", algorithms = listOf(RS256), extra = extra), NATIVE_APP))
            .isEqualTo(AlgorithmNotSupported)
        assertThat(checker.check(creationRequest("example.com", extra = extra), NATIVE_APP))
            .isEqualTo(CrossPlatformAuthenticatorRequired)
    }

    @Test
    fun `a relying party that is the selected account's server is refused`() {
        whenever(ownServerMatcher.matches("passbolt.example.com")).thenReturn(true)

        assertThat(checker.check(creationRequest("passbolt.example.com"), NATIVE_APP)).isEqualTo(RelyingPartyIsOwnServer)
        assertThat(checker.check(creationRequest("example.com"), NATIVE_APP)).isInstanceOf(Accepted::class.java)
    }

    @Test
    fun `a public suffix is reported before the algorithms and the own server are looked at`() {
        val check = checker.check(creationRequest("github.io", algorithms = listOf(RS256)), NATIVE_APP)

        assertThat(check).isEqualTo(RelyingPartyIdIsPublicSuffix)
        verifyNoInteractions(ownServerMatcher)
    }

    private fun creationRequest(
        rpId: String,
        algorithms: List<Int> = listOf(ES256),
        extra: String = "",
    ): String {
        val parameters = algorithms.joinToString(",") { """{"type":"public-key","alg":$it}""" }
        return """{"rp":{"id":"$rpId"},"user":{"id":"dXNlci0x"},"challenge":"AAECAw","pubKeyCredParams":[$parameters]$extra}"""
    }

    private companion object {
        private const val CREATION_REQUEST_WITHOUT_RP_ID = """{"rp":{"name":"Example"},"user":{"id":"dXNlci0x"},"challenge":"AAECAw"}"""
        private const val ES256 = -7
        private const val RS256 = -257
        private const val EDDSA = -8
        private val LISTED_SUFFIXES = setOf("com", "co.uk", "github.io")
        private val NATIVE_APP = NativeApp("com.example.app", "apk-key-hash")
    }
}
