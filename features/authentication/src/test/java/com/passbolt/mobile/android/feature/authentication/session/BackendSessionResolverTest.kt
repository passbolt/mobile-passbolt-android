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

package com.passbolt.mobile.android.feature.authentication.session

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.architecture.result.DomainResult
import com.passbolt.mobile.android.core.architecture.result.DomainResult.Incomplete.Error.Reason.OFFLINE
import com.passbolt.mobile.android.core.architecture.result.DomainResult.Incomplete.Error.Reason.SERVER
import com.passbolt.mobile.android.core.architecture.result.DomainResult.Incomplete.Error.Reason.TIMEOUT
import com.passbolt.mobile.android.core.architecture.result.DomainResult.Incomplete.Error.Reason.UNKNOWN
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetSessionExpiryUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetSessionExpiryUseCase.Output.JwtAlreadyExpired
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetSessionExpiryUseCase.Output.JwtWillExpire
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetSessionExpiryUseCase.Output.NoJwt
import com.passbolt.mobile.android.feature.authentication.auth.usecase.RefreshSessionUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.RefreshSessionUseCase.Output.Failure
import com.passbolt.mobile.android.feature.authentication.auth.usecase.RefreshSessionUseCase.Output.Success
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.Ready
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.ServerUnavailable
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.SignInRequired
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.time.ZonedDateTime

class BackendSessionResolverTest {
    private val getSessionExpiryUseCase = mock<GetSessionExpiryUseCase>()
    private val refreshSessionUseCase = mock<RefreshSessionUseCase>()

    private val resolver = BackendSessionResolver(getSessionExpiryUseCase, refreshSessionUseCase)

    @Test
    fun `a session that outlives the skew is ready without a refresh`() =
        runTest {
            whenever(getSessionExpiryUseCase.execute(Unit)).thenReturn(JwtWillExpire(ZonedDateTime.now().plusSeconds(60)))

            assertThat(resolver.resolve()).isEqualTo(Ready)

            verifyNoInteractions(refreshSessionUseCase)
        }

    @Test
    fun `a session that ends within the skew is refreshed`() =
        runTest {
            whenever(getSessionExpiryUseCase.execute(Unit)).thenReturn(JwtWillExpire(ZonedDateTime.now().plusSeconds(5)))
            wheneverBlocking { refreshSessionUseCase.execute(Unit) }.thenReturn(Success)

            assertThat(resolver.resolve()).isEqualTo(Ready)
        }

    @Test
    fun `an expired session is ready once refreshed`() =
        runTest {
            whenever(getSessionExpiryUseCase.execute(Unit)).thenReturn(JwtAlreadyExpired)
            wheneverBlocking { refreshSessionUseCase.execute(Unit) }.thenReturn(Success)

            assertThat(resolver.resolve()).isEqualTo(Ready)
        }

    @Test
    fun `a refresh the server rejects needs a sign in`() =
        runTest {
            whenever(getSessionExpiryUseCase.execute(Unit)).thenReturn(JwtAlreadyExpired)
            wheneverBlocking { refreshSessionUseCase.execute(Unit) }.thenReturn(Failure(DomainResult.Incomplete.Unauthorized))

            assertThat(resolver.resolve()).isEqualTo(SignInRequired)
        }

    @Test
    fun `a refresh that fails for an unknown reason needs a sign in`() =
        runTest {
            whenever(getSessionExpiryUseCase.execute(Unit)).thenReturn(JwtAlreadyExpired)
            wheneverBlocking { refreshSessionUseCase.execute(Unit) }
                .thenReturn(Failure(DomainResult.Incomplete.Error(UNKNOWN, "no refresh token")))

            assertThat(resolver.resolve()).isEqualTo(SignInRequired)
        }

    @Test
    fun `a refresh that cannot reach the server reports the server unavailable`() =
        runTest {
            whenever(getSessionExpiryUseCase.execute(Unit)).thenReturn(JwtAlreadyExpired)
            listOf(OFFLINE, TIMEOUT, SERVER).forEach { reason ->
                wheneverBlocking { refreshSessionUseCase.execute(Unit) }
                    .thenReturn(Failure(DomainResult.Incomplete.Error(reason, null)))

                assertThat(resolver.resolve()).isEqualTo(ServerUnavailable)
            }
        }

    @Test
    fun `no session needs a sign in without a refresh`() =
        runTest {
            whenever(getSessionExpiryUseCase.execute(Unit)).thenReturn(NoJwt)

            assertThat(resolver.resolve()).isEqualTo(SignInRequired)

            verifyNoInteractions(refreshSessionUseCase)
        }
}
