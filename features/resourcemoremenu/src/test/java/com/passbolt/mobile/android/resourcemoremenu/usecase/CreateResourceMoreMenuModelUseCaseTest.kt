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

package com.passbolt.mobile.android.resourcemoremenu.usecase

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.domain.rbac.usecase.GetRbacRulesUseCase
import com.passbolt.mobile.android.domain.resources.usecase.db.GetLocalResourceUseCase
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.RbacModel
import com.passbolt.mobile.android.ui.RbacRuleModel.ALLOW
import com.passbolt.mobile.android.ui.ResourceMoreMenuModel.DescriptionOption.HAS_METADATA_DESCRIPTION
import com.passbolt.mobile.android.ui.ResourceMoreMenuModel.DescriptionOption.HAS_NOTE
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.mockito.Mockito.mock
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.stub
import java.time.ZonedDateTime

class CreateResourceMoreMenuModelUseCaseTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(jsonModelModule)
        }

    private val mockGetLocalResourceUseCase = mock<GetLocalResourceUseCase>()
    private val mockGetRbacRulesUseCase = mock<GetRbacRulesUseCase>()

    private val useCase =
        CreateResourceMoreMenuModelUseCase(
            getLocalResourceUseCase = mockGetLocalResourceUseCase,
            getRbacRulesUseCase = mockGetRbacRulesUseCase,
        )

    @Before
    fun setUp() {
        mockGetRbacRulesUseCase.stub {
            on { execute(Unit) } doReturn GetRbacRulesUseCase.Output(ALL_ALLOWED_RBAC)
        }
    }

    @Test
    fun `passkey menu offers no password copy even when rbac allows copying`() =
        runTest {
            mockGetLocalResourceUseCase.stub {
                on { execute(any()) } doReturn GetLocalResourceUseCase.Output(PASSKEY_RESOURCE)
            }

            val menuModel = useCase.execute(CreateResourceMoreMenuModelUseCase.Input(RESOURCE_ID)).resourceMenuModel

            assertThat(menuModel.canCopy).isFalse()
            assertThat(menuModel.canEdit).isTrue()
            assertThat(menuModel.canDelete).isTrue()
            assertThat(menuModel.canShare).isTrue()
            assertThat(menuModel.descriptionOptions).containsExactly(HAS_METADATA_DESCRIPTION)
        }

    @Test
    fun `password menu offers password copy when rbac allows copying`() =
        runTest {
            mockGetLocalResourceUseCase.stub {
                on { execute(any()) } doReturn GetLocalResourceUseCase.Output(PASSWORD_RESOURCE)
            }

            val menuModel = useCase.execute(CreateResourceMoreMenuModelUseCase.Input(RESOURCE_ID)).resourceMenuModel

            assertThat(menuModel.canCopy).isTrue()
            assertThat(menuModel.descriptionOptions).containsExactly(HAS_METADATA_DESCRIPTION, HAS_NOTE)
        }

    private companion object {
        private const val RESOURCE_ID = "resourceId"

        private val ALL_ALLOWED_RBAC =
            RbacModel(
                passwordPreviewRule = ALLOW,
                passwordCopyRule = ALLOW,
                tagsUseRule = ALLOW,
                shareViewRule = ALLOW,
                foldersUseRule = ALLOW,
            )

        private fun resource(
            slug: String,
            metadataJson: String,
        ) = ResourceUiModel(
            resourceId = RESOURCE_ID,
            resourceTypeId = "resourceTypeId",
            slug = slug,
            folderId = null,
            permission = ResourcePermission.OWNER,
            favouriteId = null,
            modified = ZonedDateTime.now(),
            expiry = null,
            metadataJsonModel = MetadataJsonModel(metadataJson),
            metadataKeyId = null,
            metadataKeyType = null,
        )

        private val PASSKEY_RESOURCE by lazy {
            resource(
                slug = "v5-passkey",
                metadataJson =
                    """
                    {
                        "name": "passbolt.local",
                        "username": "john@passbolt.com",
                        "uris": ["https://passbolt.local"],
                        "passkey": {
                            "rp_id": "passbolt.local",
                            "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ",
                            "user_handle": "dXNlci1oYW5kbGU",
                            "prf_support": true
                        }
                    }
                    """.trimIndent(),
            )
        }

        private val PASSWORD_RESOURCE by lazy {
            resource(
                slug = "v5-default",
                metadataJson =
                    """
                    {
                        "name": "Passbolt",
                        "username": "john@passbolt.com",
                        "uris": ["https://passbolt.local"]
                    }
                    """.trimIndent(),
            )
        }
    }
}
