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

package com.passbolt.mobile.android.domain.folders.usecase

import android.database.SQLException
import com.passbolt.mobile.android.core.architecture.result.DomainResult
import com.passbolt.mobile.android.core.mvp.authentication.AuthenticatedUseCaseOutput
import com.passbolt.mobile.android.core.mvp.authentication.CompleteAuthenticatedOutput
import com.passbolt.mobile.android.core.mvp.authentication.IncompleteAuthenticatedOutput
import com.passbolt.mobile.android.domain.folders.model.FolderModel
import com.passbolt.mobile.android.domain.folders.model.FolderModelWithAttributes
import timber.log.Timber

class FolderSharedStateInteractor(
    private val fetchFolderPermissionsUseCase: FetchFolderPermissionsUseCase,
    private val addLocalFolderPermissionsUseCase: AddLocalFolderPermissionsUseCase,
    private val updateLocalFoldersIsSharedUseCase: UpdateLocalFoldersIsSharedUseCase,
) {
    suspend fun updateLocalSharedState(folder: FolderModel): Output =
        when (
            val fetchOutput =
                fetchFolderPermissionsUseCase.execute(FetchFolderPermissionsUseCase.Input(folder.folderId))
        ) {
            is FetchFolderPermissionsUseCase.Output.Failure -> {
                Timber.e("Failed to fetch folder permissions for updating local shared state")
                Output.Failure(fetchOutput.incomplete)
            }
            is FetchFolderPermissionsUseCase.Output.Success -> {
                try {
                    addLocalFolderPermissionsUseCase.execute(
                        AddLocalFolderPermissionsUseCase.Input(
                            listOf(FolderModelWithAttributes(folder, fetchOutput.permissions)),
                        ),
                    )
                    updateLocalFoldersIsSharedUseCase.execute(Unit)
                    Timber.d("Updated local folder shared state")
                    Output.Success
                } catch (exception: SQLException) {
                    Timber.e(exception, "Failed to update local folder shared state")
                    Output.Failure(
                        DomainResult.Incomplete.Error(DomainResult.Incomplete.Error.Reason.UNKNOWN, exception.message),
                    )
                }
            }
        }

    sealed class Output : AuthenticatedUseCaseOutput {
        data object Success : Output(), CompleteAuthenticatedOutput

        data class Failure(
            override val incomplete: DomainResult.Incomplete,
        ) : Output(),
            IncompleteAuthenticatedOutput
    }
}
