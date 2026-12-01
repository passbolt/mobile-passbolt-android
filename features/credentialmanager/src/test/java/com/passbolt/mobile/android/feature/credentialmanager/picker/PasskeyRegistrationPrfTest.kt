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

package com.passbolt.mobile.android.feature.credentialmanager.picker

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfEvaluator
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfValues
import com.passbolt.mobile.android.core.webauthn.toBase64Url
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.CannotCreateWithCurrentConfig
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

internal class PasskeyRegistrationPrfTest : PasskeyRegistrationInteractorTestSetup() {
    @Test
    fun `a request that asks for prf without inputs is answered with enabled true after the credProps result`() =
        runTest {
            val registration = interactor.register(creationRequest(extensions = prfExtension(first = null)), BROWSER) as Registered

            assertThat(extensionResults(registration).toString()).isEqualTo("""{"credProps":{"rk":true},"prf":{"enabled":true}}""")
        }

    @Test
    fun `a prf input is answered with the output of the seed stored with user verification`() =
        runTest {
            val registration = interactor.register(creationRequest(extensions = prfExtension()), BROWSER) as Registered

            assertThat(extensionResults(registration)["prf"].asJsonObject.toString())
                .isEqualTo("""{"enabled":true,"results":{"first":"$PRF_OUTPUT"}}""")
            val hmacCredentials = createdSecretMembers()["passkey"].asJsonObject["hmac_credentials"].asJsonObject
            assertThat(hmacCredentials["cred_with_uv"].asString).isEqualTo(credWithUvBase64Url)
        }

    @Test
    fun `two prf inputs are answered with two outputs`() =
        runTest {
            val request = creationRequest(extensions = prfExtension(second = SECOND_PRF_INPUT))

            val registration = interactor.register(request, BROWSER) as Registered

            assertThat(extensionResults(registration)["prf"].asJsonObject.toString())
                .isEqualTo("""{"enabled":true,"results":{"first":"$PRF_OUTPUT","second":"$SECOND_PRF_OUTPUT"}}""")
        }

    @Test
    fun `a request without the prf extension gets no prf result and nothing is evaluated`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()

            val registration = interactor(evaluator).register(creationRequest(), BROWSER) as Registered

            assertThat(extensionResults(registration).toString()).isEqualTo("""{"credProps":{"rk":true}}""")
            verifyNoInteractions(evaluator)
        }

    @Test
    fun `a prf output is never computed when the resource cannot be saved`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()

            (creationFailures() + metadataKeyReviews() + CannotCreateWithCurrentConfig).forEach { failure ->
                whenever { resourceCreateActionsInteractor.createGenericResource(any(), anyOrNull(), any(), any()) }
                    .thenReturn(flowOf(failure))

                assertThat(interactor(evaluator).register(creationRequest(extensions = prfExtension()), BROWSER))
                    .isNotInstanceOf(Registered::class.java)
            }
            verifyNoInteractions(evaluator)
        }

    @Test
    fun `the prf output is computed only after the resource was saved`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()
            whenever(evaluator.evaluate(any<ByteArray>(), any<PasskeyPrfValues>()))
                .thenReturn(PasskeyPrfValues(ByteArray(32) { 5 }, null))

            interactor(evaluator).register(creationRequest(extensions = prfExtension()), BROWSER)

            inOrder(resourceCreateActionsInteractor, evaluator) {
                verify(resourceCreateActionsInteractor).createGenericResource(any(), anyOrNull(), any(), any())
                verify(evaluator).evaluate(any<ByteArray>(), any<PasskeyPrfValues>())
            }
        }

    @Test
    fun `an evaluation that throws still returns the saved passkey, as prf enabled without results`() =
        runTest {
            val evaluator = mock<PasskeyPrfEvaluator>()
            whenever(evaluator.evaluate(any<ByteArray>(), any<PasskeyPrfValues>()))
                .thenThrow(IllegalArgumentException("PRF seed must be 32 bytes"))

            val registration = interactor(evaluator).register(creationRequest(extensions = prfExtension()), BROWSER) as Registered

            assertThat(extensionResults(registration)["prf"].asJsonObject.toString()).isEqualTo("""{"enabled":true}""")
            assertThat(credWithUv).isEqualTo(ByteArray(credWithUv.size))
        }

    @Test
    fun `the prf results are wiped once the response is built`() =
        runTest {
            val results = PasskeyPrfValues(ByteArray(32) { 5 }, ByteArray(32) { 6 })
            val evaluator = mock<PasskeyPrfEvaluator>()
            whenever(evaluator.evaluate(any<ByteArray>(), any<PasskeyPrfValues>())).thenReturn(results)

            val registration = interactor(evaluator).register(creationRequest(extensions = prfExtension()), BROWSER) as Registered

            val returned = extensionResults(registration)["prf"].asJsonObject["results"].asJsonObject
            assertThat(returned["first"].asString).isEqualTo(ByteArray(32) { 5 }.toBase64Url())
            assertThat(returned["second"].asString).isEqualTo(ByteArray(32) { 6 }.toBase64Url())
            assertThat(results.first).isEqualTo(ByteArray(32))
            assertThat(results.second).isEqualTo(ByteArray(32))
        }
}
