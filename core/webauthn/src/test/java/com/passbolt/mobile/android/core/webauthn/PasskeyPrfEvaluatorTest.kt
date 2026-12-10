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
import org.junit.Assert.assertThrows
import org.junit.Test

class PasskeyPrfEvaluatorTest {
    private val evaluator = PasskeyPrfEvaluator()

    @Test
    fun `the first input of the WebAuthn test vector gives its result`() {
        val output = evaluator.evaluate(W3C_CRED_RANDOM_HEX.hexToBytes(), W3C_EVAL_FIRST_HEX.hexToBytes())

        assertThat(output.toHex()).isEqualTo("3c33e07d202c3b029cc21f1722767021bf27d595933b3d2b6a1b9d5dddc77fae")
    }

    @Test
    fun `the second input of the WebAuthn test vector gives its result`() {
        val output = evaluator.evaluate(W3C_CRED_RANDOM_HEX.hexToBytes(), W3C_EVAL_SECOND_HEX.hexToBytes())

        assertThat(output.toHex()).isEqualTo("a62a8773b19cda90d7ed4ef72a80a804320dbd3997e2f663805ad1fd3293d50b")
    }

    @Test
    fun `the outputs equal the reference values of the iOS tests`() {
        val first = evaluator.evaluate(sequentialSeed(), "first".toByteArray())
        val second = evaluator.evaluate(sequentialSeed(), "second".toByteArray())

        assertThat(first.toHex()).isEqualTo("a3082ca05c746778aecc8f5ce1b29e40e9da55544268f42b34e6ec139574bf8b")
        assertThat(second.toHex()).isEqualTo("a45d509c25e587d9d3d7b474bf6d487f84b9667d4c966ef4de28f8f36401dbac")
    }

    @Test
    fun `an empty input is evaluated like any other input`() {
        val output = evaluator.evaluate(sequentialSeed(), ByteArray(0))

        assertThat(output.toHex()).isEqualTo("48bece38d6fc9b3b113bcc29420cb0f575c258a83d37330c252ff5477dae419a")
    }

    @Test
    fun `the output is 32 bytes and the same for the same seed and input`() {
        val input = ByteArray(1000) { 7 }

        val output = evaluator.evaluate(sequentialSeed(), input)

        assertThat(output).hasLength(32)
        assertThat(evaluator.evaluate(sequentialSeed(), input)).isEqualTo(output)
    }

    @Test
    fun `another input or another seed gives another output`() {
        val output = evaluator.evaluate(sequentialSeed(), "first".toByteArray())

        assertThat(evaluator.evaluate(sequentialSeed(), "firsu".toByteArray())).isNotEqualTo(output)
        assertThat(evaluator.evaluate(ByteArray(32) { 1 }, "first".toByteArray())).isNotEqualTo(output)
    }

    @Test
    fun `the seed and the input are left untouched`() {
        val seed = sequentialSeed()
        val input = "first".toByteArray()

        evaluator.evaluate(seed, input)

        assertThat(seed).isEqualTo(sequentialSeed())
        assertThat(input).isEqualTo("first".toByteArray())
    }

    @Test
    fun `a seed that is not 32 bytes is refused`() {
        assertThrows(IllegalArgumentException::class.java) { evaluator.evaluate(ByteArray(0), "first".toByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { evaluator.evaluate(ByteArray(31), "first".toByteArray()) }
        assertThrows(IllegalArgumentException::class.java) { evaluator.evaluate(ByteArray(33), "first".toByteArray()) }
    }

    @Test
    fun `two inputs are evaluated one by one with the same seed`() {
        val values = PasskeyPrfValues(W3C_EVAL_FIRST_HEX.hexToBytes(), W3C_EVAL_SECOND_HEX.hexToBytes())

        val results = evaluator.evaluate(W3C_CRED_RANDOM_HEX.hexToBytes(), values)

        assertThat(results.first.toHex()).isEqualTo("3c33e07d202c3b029cc21f1722767021bf27d595933b3d2b6a1b9d5dddc77fae")
        assertThat(results.second!!.toHex()).isEqualTo("a62a8773b19cda90d7ed4ef72a80a804320dbd3997e2f663805ad1fd3293d50b")
    }

    @Test
    fun `a single input gives a single result`() {
        val results = evaluator.evaluate(sequentialSeed(), PasskeyPrfValues("first".toByteArray(), null))

        assertThat(results.first.toHex()).isEqualTo("a3082ca05c746778aecc8f5ce1b29e40e9da55544268f42b34e6ec139574bf8b")
        assertThat(results.second).isNull()
    }

    @Test
    fun `a seed that is not 32 bytes is refused for a pair of inputs too`() {
        val values = PasskeyPrfValues("first".toByteArray(), "second".toByteArray())

        assertThrows(IllegalArgumentException::class.java) { evaluator.evaluate(ByteArray(31), values) }
    }

    private fun sequentialSeed() = ByteArray(32) { it.toByte() }

    private companion object {
        private const val W3C_CRED_RANDOM_HEX = "437e065e723a98b2f08f39d8baf7c53ecb3c363c5e5104bdaaf5d5ca2e028154"
        private const val W3C_EVAL_FIRST_HEX = "576562417574686e20505246207465737420766563746f727302"
        private const val W3C_EVAL_SECOND_HEX = "576562417574686e20505246207465737420766563746f727303"
    }
}
