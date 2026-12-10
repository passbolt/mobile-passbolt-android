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

import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteria
import com.passbolt.mobile.android.domain.resources.usecase.db.GetLocalResourcesUseCase
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.ResourceUiModel
import timber.log.Timber

class PasskeyCandidatesProvider(
    private val getLocalResourcesUseCase: GetLocalResourcesUseCase,
    private val passkeyMatcher: PasskeyMatcher,
) {
    suspend fun passkeysMatching(criteria: PasskeyMatchCriteria): List<PasskeyCandidate> {
        val candidates = localPasskeys().mapNotNull { it.toPasskeyCandidate() }
        return candidates.filter { passkeyMatcher.matches(it, criteria) }
    }

    suspend fun passkeyById(resourceId: String): PasskeyCandidate? {
        val candidate = localPasskeys().firstOrNull { it.resourceId == resourceId }?.toPasskeyCandidate()
        Timber.d("[CredMan] Local passkey resolved by id with complete metadata: %b", candidate != null)
        return candidate
    }

    private suspend fun localPasskeys(): List<ResourceUiModel> =
        getLocalResourcesUseCase.execute(GetLocalResourcesUseCase.Input(setOf(V5Passkey.slug))).resources
}
