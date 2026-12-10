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

package com.passbolt.mobile.android.domain.resources.usecase

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.domain.metadata.usecase.GetMetadataTypesSettingsUseCase
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase.Output.CreationContentType
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase.Output.NotPossibleNotCreateResource
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.LeadingContentType
import com.passbolt.mobile.android.ui.LeadingContentType.PASSKEY
import com.passbolt.mobile.android.ui.MetadataTypeModel
import com.passbolt.mobile.android.ui.MetadataTypeModel.V4
import com.passbolt.mobile.android.ui.MetadataTypeModel.V5
import com.passbolt.mobile.android.ui.MetadataTypesSettingsModel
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
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub

class GetDefaultCreateContentTypeUseCaseTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                module {
                    single { mock<GetMetadataTypesSettingsUseCase>() }
                    singleOf(::GetDefaultCreateContentTypeUseCase)
                },
            )
        }

    private val useCase: GetDefaultCreateContentTypeUseCase by inject()

    @Test
    fun `passkey creation is not possible when v5 is the default metadata type`() =
        runTest {
            stubDefaultMetadataType(V5)

            val output = useCase.execute(GetDefaultCreateContentTypeUseCase.Input(PASSKEY))

            assertThat(output).isEqualTo(NotPossibleNotCreateResource)
        }

    @Test
    fun `passkey creation is not possible when v4 is the default metadata type`() =
        runTest {
            stubDefaultMetadataType(V4)

            val output = useCase.execute(GetDefaultCreateContentTypeUseCase.Input(PASSKEY))

            assertThat(output).isEqualTo(NotPossibleNotCreateResource)
        }

    @Test
    fun `no leading content type creates a passkey resource`() =
        runTest {
            val createdContentTypes =
                MetadataTypeModel.entries
                    .flatMap { metadataType ->
                        stubDefaultMetadataType(metadataType)
                        LeadingContentType.entries.map { leadingContentType ->
                            useCase.execute(GetDefaultCreateContentTypeUseCase.Input(leadingContentType))
                        }
                    }.filterIsInstance<CreationContentType>()
                    .map { it.contentType }

            assertThat(createdContentTypes).isNotEmpty()
            assertThat(createdContentTypes).doesNotContain(V5Passkey)
        }

    private fun stubDefaultMetadataType(metadataType: MetadataTypeModel) {
        get<GetMetadataTypesSettingsUseCase>().stub {
            on { execute(Unit) } doReturn
                GetMetadataTypesSettingsUseCase.Output(
                    MetadataTypesSettingsModel(
                        defaultMetadataType = metadataType,
                        defaultFolderType = metadataType,
                        defaultTagType = metadataType,
                        allowCreationOfV5Resources = true,
                        allowCreationOfV5Folders = true,
                        allowCreationOfV5Tags = true,
                        allowCreationOfV4Resources = true,
                        allowCreationOfV4Folders = true,
                        allowCreationOfV4Tags = true,
                        allowV4V5Upgrade = false,
                        allowV5V4Downgrade = false,
                    ),
                )
        }
    }
}
