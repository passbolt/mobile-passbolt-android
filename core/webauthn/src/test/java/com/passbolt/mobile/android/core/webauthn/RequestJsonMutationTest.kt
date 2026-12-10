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
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.TestVectors.BROWSER
import com.passbolt.mobile.android.core.webauthn.TestVectors.NATIVE_APP
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject

class RequestJsonMutationTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(webAuthnTestModule)
        }

    private val creationParser: PasskeyCreationOptionsParser by inject()
    private val requestParser: PasskeyRequestOptionsParser by inject()
    private val matchCriteriaParser: PasskeyMatchCriteriaParser by inject()

    @Test
    fun `the unmutated requests parse`() {
        assertThat(creationParser.parse(CREATION_REQUEST, BROWSER)).isInstanceOf(Parsed::class.java)
        assertThat(requestParser.parse(ASSERTION_REQUEST, BROWSER)).isInstanceOf(Parsed::class.java)
        assertThat(matchCriteriaParser.parse(ASSERTION_REQUEST, BROWSER)).isInstanceOf(Parsed::class.java)
    }

    @Test
    fun `every single member mutation of a creation request is answered and never thrown`() {
        val mutations = JsonMutations.mutationsOf(CREATION_REQUEST)

        assertThat(mutations.size).isAtLeast(100)
        mutations.forEach { mutated ->
            assertWithMessage(mutated).that(runCatching { creationParser.parse(mutated, BROWSER) }.isSuccess).isTrue()
            assertWithMessage(mutated).that(runCatching { creationParser.parse(mutated, NATIVE_APP) }.isSuccess).isTrue()
        }
    }

    @Test
    fun `every single member mutation of an assertion request is answered and never thrown`() {
        val mutations = JsonMutations.mutationsOf(ASSERTION_REQUEST)

        assertThat(mutations.size).isAtLeast(50)
        mutations.forEach { mutated ->
            assertWithMessage(mutated).that(runCatching { requestParser.parse(mutated, BROWSER) }.isSuccess).isTrue()
            assertWithMessage(mutated).that(runCatching { requestParser.parse(mutated, NATIVE_APP) }.isSuccess).isTrue()
            assertWithMessage(mutated).that(runCatching { matchCriteriaParser.parse(mutated, BROWSER) }.isSuccess).isTrue()
            assertWithMessage(mutated).that(runCatching { matchCriteriaParser.parse(mutated, NATIVE_APP) }.isSuccess).isTrue()
        }
    }

    @Test
    fun `every truncation of the requests is answered and never thrown`() {
        CREATION_REQUEST.indices.forEach { length ->
            val truncated = CREATION_REQUEST.substring(0, length)
            assertWithMessage(truncated).that(runCatching { creationParser.parse(truncated, BROWSER) }.isSuccess).isTrue()
        }
        ASSERTION_REQUEST.indices.forEach { length ->
            val truncated = ASSERTION_REQUEST.substring(0, length)
            assertWithMessage(truncated).that(runCatching { requestParser.parse(truncated, NATIVE_APP) }.isSuccess).isTrue()
            assertWithMessage(truncated).that(runCatching { matchCriteriaParser.parse(truncated, NATIVE_APP) }.isSuccess).isTrue()
        }
    }

    @Test
    fun `every truncation of a request is refused, only the whole request parses`() {
        CREATION_REQUEST.indices.forEach { length ->
            val truncated = CREATION_REQUEST.substring(0, length)
            assertWithMessage(truncated).that(creationParser.parse(truncated, BROWSER)).isNotInstanceOf(Parsed::class.java)
        }
    }

    private companion object {
        private const val CREATION_REQUEST =
            """{"rp":{"id":"example.com","name":"Example"},"user":{"id":"dXNlci0x","name":"alice","displayName":"Alice"},""" +
                """"challenge":"AAECAw","pubKeyCredParams":[{"type":"public-key","alg":-7}],""" +
                """"excludeCredentials":[{"type":"public-key","id":"BAUG","transports":["internal"]}],"attestation":"none"}"""
        private const val ASSERTION_REQUEST =
            """{"rpId":"example.com","challenge":"AAECAw","allowCredentials":[{"type":"public-key","id":"BAUG"}],""" +
                """"userVerification":"required"}"""
    }
}
