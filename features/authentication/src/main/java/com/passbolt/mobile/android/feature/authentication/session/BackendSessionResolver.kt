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

import com.passbolt.mobile.android.core.architecture.result.DomainResult
import com.passbolt.mobile.android.core.architecture.result.DomainResult.Incomplete.Error.Reason.OFFLINE
import com.passbolt.mobile.android.core.architecture.result.DomainResult.Incomplete.Error.Reason.SERVER
import com.passbolt.mobile.android.core.architecture.result.DomainResult.Incomplete.Error.Reason.TIMEOUT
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
import timber.log.Timber
import java.time.ZonedDateTime

class BackendSessionResolver(
    private val getSessionExpiryUseCase: GetSessionExpiryUseCase,
    private val refreshSessionUseCase: RefreshSessionUseCase,
) {
    suspend fun resolve(): BackendSessionReadiness =
        when (val expiry = getSessionExpiryUseCase.execute(Unit)) {
            is JwtWillExpire -> resolveExpiring(expiry.accessTokenExpirySeconds)
            JwtAlreadyExpired -> {
                Timber.d("[Session] Session is expired, refreshing in background")
                refreshed()
            }
            NoJwt -> {
                Timber.d("[Session] Access token expiry is null")
                SignInRequired
            }
        }

    private suspend fun resolveExpiring(accessTokenExpiry: ZonedDateTime): BackendSessionReadiness =
        if (accessTokenExpiry.isAfter(ZonedDateTime.now().plusSeconds(SESSION_DURATION_BEFORE_SKEW_SECONDS))) {
            Timber.d("[Session] Session is valid for request")
            Ready
        } else {
            Timber.d("[Session] Session may end before finishing current request, refreshing in background")
            refreshed()
        }

    private suspend fun refreshed(): BackendSessionReadiness {
        Timber.d("[Session] Starting background session refresh")
        return when (val refresh = refreshSessionUseCase.execute(Unit)) {
            Success -> {
                Timber.d("[Session] Background session refresh succeeded")
                Ready
            }
            is Failure ->
                if (isServerUnavailable(refresh.incomplete)) {
                    Timber.w("[Session] Background session refresh could not reach the server")
                    ServerUnavailable
                } else {
                    Timber.d("[Session] Background session refresh did not succeed - launching sign in")
                    SignInRequired
                }
        }
    }

    private fun isServerUnavailable(incomplete: DomainResult.Incomplete): Boolean =
        incomplete is DomainResult.Incomplete.Error && incomplete.reason in SERVER_UNAVAILABLE_REASONS

    private companion object {
        private val SERVER_UNAVAILABLE_REASONS = setOf(OFFLINE, TIMEOUT, SERVER)
    }
}
