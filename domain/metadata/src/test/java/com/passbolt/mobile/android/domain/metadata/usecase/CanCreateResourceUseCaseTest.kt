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

package com.passbolt.mobile.android.domain.metadata.usecase

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.domain.folders.usecase.GetLocalFolderDetailsUseCase
import com.passbolt.mobile.android.domain.metadata.usecase.db.GetLocalMetadataKeysUseCase
import com.passbolt.mobile.android.ui.MetadataKeysSettingsModel
import com.passbolt.mobile.android.ui.MetadataTypeModel
import com.passbolt.mobile.android.ui.MetadataTypesSettingsModel
import com.passbolt.mobile.android.ui.ParsedMetadataKeyModel
import com.passbolt.mobile.android.ui.ParsedMetadataPrivateKeyModel
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class CanCreateResourceUseCaseTest {
    private val getMetadataTypesSettingsUseCase = mock<GetMetadataTypesSettingsUseCase>()
    private val getMetadataKeysSettingsUseCase = mock<GetMetadataKeysSettingsUseCase>()
    private val getLocalMetadataKeysUseCase = mock<GetLocalMetadataKeysUseCase>()
    private val getLocalFolderDetailsUseCase = mock<GetLocalFolderDetailsUseCase>()

    private val useCase =
        CanCreateResourceUseCase(
            getMetadataTypesSettingsUseCase = getMetadataTypesSettingsUseCase,
            getMetadataKeysSettingsUseCase = getMetadataKeysSettingsUseCase,
            getLocalMetadataKeysUseCase = getLocalMetadataKeysUseCase,
            getLocalFolderDetailsUseCase = getLocalFolderDetailsUseCase,
        )

    @Test
    fun `no local encryption key denies creation requiring the shared key`() =
        runTest {
            whenever(getMetadataTypesSettingsUseCase.execute(Unit)).thenReturn(
                GetMetadataTypesSettingsUseCase.Output(
                    MetadataTypesSettingsModel(
                        defaultMetadataType = MetadataTypeModel.V5,
                        defaultFolderType = MetadataTypeModel.V5,
                        defaultTagType = MetadataTypeModel.V5,
                        allowCreationOfV5Resources = true,
                        allowCreationOfV5Folders = true,
                        allowCreationOfV5Tags = true,
                        allowCreationOfV4Resources = true,
                        allowCreationOfV4Folders = true,
                        allowCreationOfV4Tags = true,
                        allowV4V5Upgrade = false,
                        allowV5V4Downgrade = false,
                    ),
                ),
            )
            whenever(getMetadataKeysSettingsUseCase.execute(Unit)).thenReturn(
                GetMetadataKeysSettingsUseCase.Output(
                    MetadataKeysSettingsModel(allowUsageOfPersonalKeys = false, zeroKnowledgeKeyShare = false),
                ),
            )
            whenever(getLocalMetadataKeysUseCase.execute(any())).thenReturn(emptyList())

            val result = useCase.execute(CanCreateResourceUseCase.Input())

            assertThat(result.canCreateResource).isFalse()
        }

    @Test
    fun `without a requested type a v4 default type allows creation without further checks`() =
        runTest {
            stubTypesSettings(defaultMetadataType = MetadataTypeModel.V4, allowCreationOfV5Resources = false)

            val result = useCase.execute(CanCreateResourceUseCase.Input())

            assertThat(result.canCreateResource).isTrue()
            verifyNoInteractions(getMetadataKeysSettingsUseCase, getLocalMetadataKeysUseCase)
        }

    @Test
    fun `a requested v5 type is denied when v5 creation is not allowed although the default type is v4`() =
        runTest {
            stubTypesSettings(defaultMetadataType = MetadataTypeModel.V4, allowCreationOfV5Resources = false)

            val result = useCase.execute(CanCreateResourceUseCase.Input(metadataType = MetadataTypeModel.V5))

            assertThat(result.canCreateResource).isFalse()
        }

    @Test
    fun `a requested v5 type is allowed with personal keys although the default type is v4`() =
        runTest {
            stubTypesSettings(defaultMetadataType = MetadataTypeModel.V4, allowCreationOfV5Resources = true)
            stubKeysSettings(allowUsageOfPersonalKeys = true)
            whenever(getLocalMetadataKeysUseCase.execute(any())).thenReturn(emptyList())

            val result = useCase.execute(CanCreateResourceUseCase.Input(metadataType = MetadataTypeModel.V5))

            assertThat(result.canCreateResource).isTrue()
        }

    @Test
    fun `a requested v5 type without personal keys is denied without a shared encryption key although the default type is v4`() =
        runTest {
            stubTypesSettings(defaultMetadataType = MetadataTypeModel.V4, allowCreationOfV5Resources = true)
            stubKeysSettings(allowUsageOfPersonalKeys = false)
            whenever(getLocalMetadataKeysUseCase.execute(any())).thenReturn(emptyList())

            val result = useCase.execute(CanCreateResourceUseCase.Input(metadataType = MetadataTypeModel.V5))

            assertThat(result.canCreateResource).isFalse()
        }

    @Test
    fun `a requested v5 type without personal keys is allowed with a shared encryption key although the default type is v4`() =
        runTest {
            stubTypesSettings(defaultMetadataType = MetadataTypeModel.V4, allowCreationOfV5Resources = true)
            stubKeysSettings(allowUsageOfPersonalKeys = false)
            val sharedKey =
                mock<ParsedMetadataKeyModel> {
                    on { metadataPrivateKeys } doReturn listOf(mock<ParsedMetadataPrivateKeyModel>())
                }
            whenever(getLocalMetadataKeysUseCase.execute(any())).thenReturn(listOf(sharedKey))

            val result = useCase.execute(CanCreateResourceUseCase.Input(metadataType = MetadataTypeModel.V5))

            assertThat(result.canCreateResource).isTrue()
        }

    private suspend fun stubTypesSettings(
        defaultMetadataType: MetadataTypeModel,
        allowCreationOfV5Resources: Boolean,
    ) {
        whenever(getMetadataTypesSettingsUseCase.execute(Unit)).thenReturn(
            GetMetadataTypesSettingsUseCase.Output(
                MetadataTypesSettingsModel(
                    defaultMetadataType = defaultMetadataType,
                    defaultFolderType = defaultMetadataType,
                    defaultTagType = defaultMetadataType,
                    allowCreationOfV5Resources = allowCreationOfV5Resources,
                    allowCreationOfV5Folders = true,
                    allowCreationOfV5Tags = true,
                    allowCreationOfV4Resources = true,
                    allowCreationOfV4Folders = true,
                    allowCreationOfV4Tags = true,
                    allowV4V5Upgrade = false,
                    allowV5V4Downgrade = false,
                ),
            ),
        )
    }

    private suspend fun stubKeysSettings(allowUsageOfPersonalKeys: Boolean) {
        whenever(getMetadataKeysSettingsUseCase.execute(Unit)).thenReturn(
            GetMetadataKeysSettingsUseCase.Output(
                MetadataKeysSettingsModel(allowUsageOfPersonalKeys = allowUsageOfPersonalKeys, zeroKnowledgeKeyShare = false),
            ),
        )
    }
}
