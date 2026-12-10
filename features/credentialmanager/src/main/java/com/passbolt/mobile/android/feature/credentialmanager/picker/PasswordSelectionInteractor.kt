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

import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractorFactory
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.DecryptionFailure
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.FetchFailure
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.Success
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.Unauthorized
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.PasswordCandidate
import com.passbolt.mobile.android.feature.credentialmanager.PasswordCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.PasswordMatchCriteria
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_DECRYPTION_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_MISSING
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.Selected
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.SelectionNoLongerMatching
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.SelectionRefused
import com.passbolt.mobile.android.feature.credentialmanager.toPasswordRequestTarget
import com.passbolt.mobile.android.ui.contentType
import kotlinx.coroutines.flow.single
import timber.log.Timber

internal class PasswordSelectionInteractor(
    private val passwordCandidatesProvider: PasswordCandidatesProvider,
    private val secretPropertiesActionsInteractorFactory: SecretPropertiesActionsInteractorFactory,
) {
    suspend fun isSelectable(
        resourceId: String,
        allowedUserNames: Set<String>,
        callerIdentity: CallerIdentity,
    ): Boolean {
        val isSelectable = matchingPassword(resourceId, allowedUserNames, callerIdentity) != null
        Timber.d("[CredMan] Password entry still matches the get request: %b", isSelectable)
        return isSelectable
    }

    suspend fun select(
        resourceId: String,
        allowedUserNames: Set<String>,
        callerIdentity: CallerIdentity,
    ): PasswordSelectionResult {
        val candidate = matchingPassword(resourceId, allowedUserNames, callerIdentity)
        if (candidate == null) {
            Timber.w("[CredMan] Password selection cancelled: the password no longer matches the get request")
            return SelectionNoLongerMatching
        }
        Timber.d("[CredMan] Fetching the password secret")
        val secretResult = secretPropertiesActionsInteractorFactory.create(candidate.resource).provideDecryptedSecret().single()
        return when (secretResult) {
            is Success -> selection(candidate, secretResult.result)
            is FetchFailure -> {
                Timber.e("[CredMan] Password selection refused: the secret could not be fetched")
                SelectionRefused(PASSWORD_FETCH_FAILURE)
            }
            is DecryptionFailure -> {
                Timber.e("[CredMan] Password selection refused: the secret could not be decrypted")
                SelectionRefused(PASSWORD_DECRYPTION_FAILURE)
            }
            is Unauthorized -> {
                Timber.e("[CredMan] Password selection refused: the session is not valid to fetch the secret")
                SelectionRefused(PASSWORD_FETCH_FAILURE)
            }
        }
    }

    private suspend fun matchingPassword(
        resourceId: String,
        allowedUserNames: Set<String>,
        callerIdentity: CallerIdentity,
    ): PasswordCandidate? =
        passwordCandidatesProvider.matchingPasswordById(
            resourceId = resourceId,
            criteria = PasswordMatchCriteria(callerIdentity.caller.toPasswordRequestTarget(), allowedUserNames),
        )

    private fun selection(
        candidate: PasswordCandidate,
        secret: SecretJsonModel,
    ): PasswordSelectionResult {
        val password = secret.getPassword(candidate.resource.contentType())
        return if (password.isNullOrEmpty()) {
            Timber.w("[CredMan] Password selection refused: the secret holds no password")
            SelectionRefused(PASSWORD_MISSING)
        } else {
            Timber.d("[CredMan] Password secret fetched and decrypted, returning the password to the caller")
            Selected(candidate.userName, password)
        }
    }
}
