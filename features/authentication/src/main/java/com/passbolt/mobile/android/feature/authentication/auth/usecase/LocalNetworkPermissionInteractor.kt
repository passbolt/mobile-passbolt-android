package com.passbolt.mobile.android.feature.authentication.auth.usecase

import com.passbolt.mobile.android.common.localnetwork.LocalNetworkPermissionProvider
import com.passbolt.mobile.android.domain.preferences.GlobalPreferencesUpdate
import com.passbolt.mobile.android.domain.preferences.usecase.GetGlobalPreferencesUseCase
import com.passbolt.mobile.android.domain.preferences.usecase.UpdateGlobalPreferencesUseCase
import timber.log.Timber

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

class LocalNetworkPermissionInteractor(
    private val localNetworkPermissionProvider: LocalNetworkPermissionProvider,
    private val getGlobalPreferencesUseCase: GetGlobalPreferencesUseCase,
    private val updateGlobalPreferencesUseCase: UpdateGlobalPreferencesUseCase,
) {
    var isPermissionMissing = false
        private set

    suspend fun shouldAskForPermission(serverUrl: String): Boolean {
        isPermissionMissing = localNetworkPermissionProvider.shouldRequestLocalNetworkPermission(serverUrl)
        return when {
            !isPermissionMissing -> false
            getGlobalPreferencesUseCase.execute(Unit).isLocalNetworkPermissionDialogHidden -> {
                Timber.d("Local network permission is missing but the user chose not to be asked")
                false
            }
            else -> true
        }
    }

    fun permissionSkipped() {
        Timber.d("Local network permission skipped by the user")
        rememberNotToAsk()
    }

    fun permissionResolved(granted: Boolean) {
        Timber.d("Local network permission ${if (granted) "granted" else "denied"}")
        isPermissionMissing = !granted
        if (!granted) {
            rememberNotToAsk()
        }
    }

    private fun rememberNotToAsk() {
        updateGlobalPreferencesUseCase.execute(GlobalPreferencesUpdate(isLocalNetworkPermissionDialogHidden = true))
    }
}
