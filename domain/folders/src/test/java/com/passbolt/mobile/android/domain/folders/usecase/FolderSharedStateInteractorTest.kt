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

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.architecture.result.DomainResult
import com.passbolt.mobile.android.core.architecture.result.DomainResult.Incomplete.Error.Reason.OFFLINE
import com.passbolt.mobile.android.core.mvp.authentication.AuthenticationState
import com.passbolt.mobile.android.domain.folders.model.FolderModel
import com.passbolt.mobile.android.domain.folders.model.FolderModelWithAttributes
import com.passbolt.mobile.android.ui.PermissionModel
import com.passbolt.mobile.android.ui.ResourcePermission
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.runTest
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.koin.test.inject
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.inOrder
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import java.time.ZonedDateTime
import kotlin.test.assertIs

@ExperimentalCoroutinesApi
class FolderSharedStateInteractorTest : KoinTest {
    private val folderSharedStateInteractor: FolderSharedStateInteractor by inject()

    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                module {
                    single { mock<FetchFolderPermissionsUseCase>() }
                    single { mock<AddLocalFolderPermissionsUseCase>() }
                    single { mock<UpdateLocalFoldersIsSharedUseCase>() }
                    singleOf(::FolderSharedStateInteractor)
                },
            )
        }

    @Test
    fun `should save fetched permissions and then update local shared state`() =
        runTest {
            stubFetchPermissionsSuccess()

            val result = folderSharedStateInteractor.updateLocalSharedState(FOLDER)

            assertIs<FolderSharedStateInteractor.Output.Success>(result)
            assertThat(result.authenticationState).isEqualTo(AuthenticationState.Authenticated)
            val addLocalFolderPermissionsUseCase = get<AddLocalFolderPermissionsUseCase>()
            val updateLocalFoldersIsSharedUseCase = get<UpdateLocalFoldersIsSharedUseCase>()
            val order = inOrder(addLocalFolderPermissionsUseCase, updateLocalFoldersIsSharedUseCase)
            order.verify(addLocalFolderPermissionsUseCase).execute(
                AddLocalFolderPermissionsUseCase.Input(
                    listOf(FolderModelWithAttributes(FOLDER, FETCHED_PERMISSIONS)),
                ),
            )
            order.verify(updateLocalFoldersIsSharedUseCase).execute(Unit)
            verify(get<FetchFolderPermissionsUseCase>()).execute(FetchFolderPermissionsUseCase.Input(FOLDER_ID))
        }

    @Test
    fun `should return failure and not touch local storage when fetching permissions fails`() =
        runTest {
            val incomplete = DomainResult.Incomplete.Error(OFFLINE, "offline")
            get<FetchFolderPermissionsUseCase>().stub {
                onBlocking { execute(any()) } doReturn FetchFolderPermissionsUseCase.Output.Failure(incomplete)
            }

            val result = folderSharedStateInteractor.updateLocalSharedState(FOLDER)

            assertIs<FolderSharedStateInteractor.Output.Failure>(result)
            assertThat(result.incomplete).isEqualTo(incomplete)
            verify(get<AddLocalFolderPermissionsUseCase>(), never()).execute(any())
            verify(get<UpdateLocalFoldersIsSharedUseCase>(), never()).execute(any())
        }

    @Test
    fun `should return unauthenticated state when fetching permissions is unauthorized`() =
        runTest {
            get<FetchFolderPermissionsUseCase>().stub {
                onBlocking { execute(any()) } doReturn
                    FetchFolderPermissionsUseCase.Output.Failure(DomainResult.Incomplete.Unauthorized)
            }

            val result = folderSharedStateInteractor.updateLocalSharedState(FOLDER)

            assertIs<FolderSharedStateInteractor.Output.Failure>(result)
            assertIs<AuthenticationState.Unauthenticated>(result.authenticationState)
        }

    @Test
    fun `should return failure when saving permissions locally throws`() =
        runTest {
            stubFetchPermissionsSuccess()
            get<AddLocalFolderPermissionsUseCase>().stub {
                onBlocking { execute(any()) }.thenThrow(android.database.SQLException())
            }

            val result = folderSharedStateInteractor.updateLocalSharedState(FOLDER)

            assertIs<FolderSharedStateInteractor.Output.Failure>(result)
            verify(get<UpdateLocalFoldersIsSharedUseCase>(), never()).execute(any())
        }

    private fun stubFetchPermissionsSuccess() {
        get<FetchFolderPermissionsUseCase>().stub {
            onBlocking { execute(any()) } doReturn FetchFolderPermissionsUseCase.Output.Success(FETCHED_PERMISSIONS)
        }
    }

    private companion object {
        private const val FOLDER_ID = "folder-id"
        private const val CURRENT_USER_ID = "current-user-id"
        private const val OTHER_USER_ID = "other-user-id"

        private val FOLDER =
            FolderModel(
                folderId = FOLDER_ID,
                parentFolderId = "parent-folder-id",
                name = "folder",
                isShared = false,
                permission = ResourcePermission.OWNER,
                modified = ZonedDateTime.now(),
            )

        private val FETCHED_PERMISSIONS =
            listOf(
                PermissionModel.UserPermissionModel(
                    permission = ResourcePermission.OWNER,
                    permissionId = "permission-1",
                    userId = CURRENT_USER_ID,
                ),
                PermissionModel.UserPermissionModel(
                    permission = ResourcePermission.READ,
                    permissionId = "permission-2",
                    userId = OTHER_USER_ID,
                ),
            )
    }
}
