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

import com.passbolt.mobile.android.core.webauthn.ParseResult.Malformed
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.ParseResult.RelyingPartyIdMissing
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteria
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteriaParser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountDataUseCase
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.Accepted
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.NotAccepted
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyTypeOfferedUseCase
import timber.log.Timber

class PasskeyBeginPhaseResolver(
    private val isPasskeyTypeOfferedUseCase: IsPasskeyTypeOfferedUseCase,
    private val isPasskeyProviderEnabledUseCase: IsPasskeyProviderEnabledUseCase,
    private val getSelectedAccountDataUseCase: GetSelectedAccountDataUseCase,
    private val resourceAccessInteractor: ResourceAccessInteractor,
    private val passkeyMatchCriteriaParser: PasskeyMatchCriteriaParser,
    private val ownServerMatcher: OwnServerMatcher,
    private val passkeyCandidatesProvider: PasskeyCandidatesProvider,
    private val passkeyCreationRequestChecker: PasskeyCreationRequestChecker,
) {
    suspend fun passkeyEntries(
        options: List<PasskeyGetOption>,
        caller: WebAuthnCaller,
    ): List<PasskeyEntry> =
        if (arePasskeysOffered()) {
            options.flatMap { entriesFor(it, caller) }
        } else {
            emptyList()
        }

    suspend fun createEntryAccountEmail(
        requestJson: String,
        caller: WebAuthnCaller?,
    ): String? =
        if (arePasskeysOffered() && isCreationRequestAccepted(requestJson, caller) && canCreateAtRoot()) {
            selectedAccountEmail()
        } else {
            null
        }

    private fun isCreationRequestAccepted(
        requestJson: String,
        caller: WebAuthnCaller?,
    ): Boolean =
        if (caller == null) {
            Timber.d("[CredMan] The caller of the begin create request is not known, the request is checked once the entry is picked")
            true
        } else {
            isAccepted(passkeyCreationRequestChecker.check(requestJson, caller))
        }

    private fun isAccepted(check: PasskeyCreationRequestCheck): Boolean =
        when (check) {
            is Accepted -> true
            is NotAccepted -> {
                Timber.w("[CredMan] No create entry offered, the creation request is not accepted: %s", check)
                false
            }
        }

    private suspend fun canCreateAtRoot(): Boolean {
        val isAllowed = resourceAccessInteractor.canCreateV5Resource(folderId = null)
        if (!isAllowed) {
            Timber.d("[CredMan] The selected account cannot create resources at the root")
        }
        return isAllowed
    }

    private fun selectedAccountEmail(): String? {
        val email = getSelectedAccountDataUseCase.execute(Unit).email
        if (email == null) {
            Timber.d("[CredMan] The selected account has no email to label the create entry with")
        }
        return email
    }

    private suspend fun entriesFor(
        option: PasskeyGetOption,
        caller: WebAuthnCaller,
    ): List<PasskeyEntry> =
        when (val result = passkeyMatchCriteriaParser.parse(option.requestJson, caller)) {
            is Parsed -> entriesFor(option, result.options)
            Malformed -> {
                Timber.w("[CredMan] Passkey option skipped: malformed request")
                emptyList()
            }
            RelyingPartyIdMissing -> {
                Timber.w("[CredMan] Passkey option skipped: no relying party id")
                emptyList()
            }
        }

    private suspend fun entriesFor(
        option: PasskeyGetOption,
        criteria: PasskeyMatchCriteria,
    ): List<PasskeyEntry> {
        if (ownServerMatcher.matches(criteria.rpId)) {
            Timber.d("[CredMan] Passkey option skipped: the relying party is the selected account's server")
            return emptyList()
        }
        val matching = passkeyCandidatesProvider.passkeysMatching(criteria)
        val isAutoSelectAllowed = criteria.allowedCredentialIds.isNotEmpty() && matching.size == 1
        return matching.map { PasskeyEntry(option.id, it, isAutoSelectAllowed) }
    }

    private suspend fun arePasskeysOffered(): Boolean = isPasskeyTypeOffered() && isPasskeyProviderEnabled()

    private suspend fun isPasskeyTypeOffered(): Boolean = isPasskeyTypeOfferedUseCase.execute(Unit).isOffered

    private suspend fun isPasskeyProviderEnabled(): Boolean = isPasskeyProviderEnabledUseCase.execute(Unit).isEnabled
}
