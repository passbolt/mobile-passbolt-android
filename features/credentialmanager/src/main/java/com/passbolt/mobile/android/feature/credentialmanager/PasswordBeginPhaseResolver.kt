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

import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountDataUseCase
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import timber.log.Timber

class PasswordBeginPhaseResolver(
    private val getSelectedAccountUseCase: GetSelectedAccountUseCase,
    private val getSelectedAccountDataUseCase: GetSelectedAccountDataUseCase,
    private val resourceAccessInteractor: ResourceAccessInteractor,
    private val passwordCandidatesProvider: PasswordCandidatesProvider,
) {
    suspend fun passwordEntries(
        options: List<PasswordGetOption>,
        caller: WebAuthnCaller,
    ): List<PasswordEntry> =
        if (hasSelectedAccount()) {
            val target = caller.toPasswordRequestTarget()
            options.flatMap { entriesFor(it, target) }
        } else {
            emptyList()
        }

    suspend fun createEntryAccountEmail(caller: WebAuthnCaller?): String? {
        if (isNativeApp(caller) || !hasSelectedAccount()) return null
        if (!resourceAccessInteractor.canCreateResource(folderId = null)) {
            Timber.d("[CredMan] The selected account cannot create resources at the root")
            return null
        }
        val email = getSelectedAccountDataUseCase.execute(Unit).email
        if (email == null) {
            Timber.d("[CredMan] The selected account has no email to label the create entry with")
        }
        return email
    }

    private suspend fun entriesFor(
        option: PasswordGetOption,
        target: PasswordRequestTarget,
    ): List<PasswordEntry> =
        passwordCandidatesProvider
            .passwordsMatching(PasswordMatchCriteria(target, option.allowedUserNames))
            .take(MAX_ENTRIES_PER_OPTION)
            .map { PasswordEntry(option.id, it) }

    private fun hasSelectedAccount(): Boolean {
        val hasSelectedAccount = getSelectedAccountUseCase.execute(Unit).selectedAccount != null
        if (!hasSelectedAccount) {
            Timber.d("[CredMan] No selected account")
        }
        return hasSelectedAccount
    }

    // blocked until autofill for native app support is added
    private fun isNativeApp(caller: WebAuthnCaller?): Boolean {
        val isNativeApp = caller is NativeApp
        if (isNativeApp) {
            Timber.d("[CredMan] No create entry offered: the caller is a native app")
        }
        return isNativeApp
    }

    private companion object {
        private const val MAX_ENTRIES_PER_OPTION = 20
    }
}
