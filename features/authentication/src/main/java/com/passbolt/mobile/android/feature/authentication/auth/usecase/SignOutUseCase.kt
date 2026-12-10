package com.passbolt.mobile.android.feature.authentication.auth.usecase

import com.passbolt.mobile.android.common.usecase.AsyncUseCase
import com.passbolt.mobile.android.common.usecase.UserIdInput
import com.passbolt.mobile.android.core.architecture.result.DomainResult
import com.passbolt.mobile.android.core.idlingresource.SignOutIdlingResource
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.core.security.runtimeauth.RuntimeAuthenticatedFlag
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.accounts.usecase.RemoveSelectedAccountUseCase
import com.passbolt.mobile.android.domain.auth.AuthRepository
import com.passbolt.mobile.android.domain.auth.SessionRepository
import com.passbolt.mobile.android.domain.auth.model.ServerSignOutStatus
import com.passbolt.mobile.android.domain.auth.usecase.GetSessionUseCase
import com.passbolt.mobile.android.domain.permissionsconfirmation.usecase.RemovePermissionsSnapshotUseCase
import timber.log.Timber

/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2021 Passbolt SA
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
class SignOutUseCase(
    private val passphraseMemoryCache: PassphraseMemoryCache,
    private val removePermissionsSnapshotUseCase: RemovePermissionsSnapshotUseCase,
    private val removeSelectedAccountUseCase: RemoveSelectedAccountUseCase,
    private val getSelectedAccountUseCase: GetSelectedAccountUseCase,
    private val authRepository: AuthRepository,
    private val getSessionUseCase: GetSessionUseCase,
    private val sessionRepository: SessionRepository,
    private val signOutIdlingResource: SignOutIdlingResource,
    private val runtimeAuthenticatedFlag: RuntimeAuthenticatedFlag,
    private val systemPromptCipherHolder: SystemPromptCipherHolder,
) : AsyncUseCase<Unit, SignOutUseCase.Output> {
    override suspend fun execute(input: Unit): Output {
        Timber.d("Signing out")
        signOutIdlingResource.setIdle(false)
        runtimeAuthenticatedFlag.isAuthenticated = false
        val serverSignOutStatus = signOutFromServer()
        passphraseMemoryCache.clear()
        systemPromptCipherHolder.discard()
        getSelectedAccountUseCase.execute(Unit).selectedAccount?.let { selectedAccount ->
            sessionRepository.removeSession(selectedAccount)
            removePermissionsSnapshotUseCase.execute(UserIdInput(selectedAccount))
            removeSelectedAccountUseCase.execute(Unit)
        }
        signOutIdlingResource.setIdle(true)
        return Output(serverSignOutStatus)
    }

    private suspend fun signOutFromServer(): ServerSignOutStatus {
        val refreshToken = getSessionUseCase.execute(Unit).refreshToken
        return if (refreshToken == null) {
            ServerSignOutStatus.NO_ACTIVE_SESSION
        } else {
            when (authRepository.signOut(refreshToken)) {
                is DomainResult.Finished -> ServerSignOutStatus.SIGNED_OUT
                is DomainResult.Incomplete -> {
                    Timber.w("Server sign out request failed; continuing with local sign out")
                    ServerSignOutStatus.SIGN_OUT_FAILED
                }
            }
        }
    }

    data class Output(
        val serverSignOutStatus: ServerSignOutStatus,
    )
}
