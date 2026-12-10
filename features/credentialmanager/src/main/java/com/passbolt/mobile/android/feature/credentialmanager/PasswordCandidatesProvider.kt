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

import com.passbolt.mobile.android.domain.resources.usecase.db.GetLocalResourcesUseCase
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.AndroidApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.WebOrigin
import com.passbolt.mobile.android.supportedresourceTypes.SupportedContentTypes.passwordSlugs
import com.passbolt.mobile.android.ui.ResourceUiModel
import timber.log.Timber

class PasswordCandidatesProvider(
    private val getLocalResourcesUseCase: GetLocalResourcesUseCase,
    private val passwordSearchTextProvider: PasswordSearchTextProvider,
    private val passwordMatcher: PasswordMatcher,
) {
    suspend fun passwordsMatching(criteria: PasswordMatchCriteria): List<PasswordCandidate> =
        when (criteria.target) {
            // blocked until autofill for native app support is added
            is AndroidApp -> {
                Timber.d("[CredMan] No password offered: the caller is a native app and its package alone does not identify it")
                emptyList()
            }
            is WebOrigin ->
                coarseCandidates(criteria.target)
                    .mapNotNull { it.toPasswordCandidate() }
                    .filter { passwordMatcher.matches(it, criteria) }
                    .sortedByDescending { it.resource.modified.toInstant() }
        }

    suspend fun matchingPasswordById(
        resourceId: String,
        criteria: PasswordMatchCriteria,
    ): PasswordCandidate? = passwordsMatching(criteria).firstOrNull { it.resource.resourceId == resourceId }

    private suspend fun coarseCandidates(target: PasswordRequestTarget): List<ResourceUiModel> =
        getLocalResourcesUseCase
            .execute(
                GetLocalResourcesUseCase.Input(
                    slugs = passwordSlugs,
                    searchQuery = passwordSearchTextProvider.provide(target),
                ),
            ).resources
}
