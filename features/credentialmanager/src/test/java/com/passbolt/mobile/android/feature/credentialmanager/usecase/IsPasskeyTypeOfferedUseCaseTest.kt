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

package com.passbolt.mobile.android.feature.credentialmanager.usecase

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.resourcetypes.usecase.ResourceTypeIdToSlugMappingProvider
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import kotlinx.coroutines.test.runTest
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.mockito.kotlin.wheneverBlocking
import java.util.UUID

class IsPasskeyTypeOfferedUseCaseTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                module {
                    single { mock<GetSelectedAccountUseCase>() }
                    single { mock<ResourceTypeIdToSlugMappingProvider>() }
                    singleOf(::IsPasskeyTypeOfferedUseCase)
                },
            )
        }

    private val getSelectedAccountUseCase: GetSelectedAccountUseCase by inject()
    private val resourceTypeIdToSlugMappingProvider: ResourceTypeIdToSlugMappingProvider by inject()
    private val useCase: IsPasskeyTypeOfferedUseCase by inject()

    @Before
    fun setUp() {
        whenever(getSelectedAccountUseCase.execute(Unit)).thenReturn(GetSelectedAccountUseCase.Output(USER_ID))
        wheneverBlocking { resourceTypeIdToSlugMappingProvider.provideMappingForSelectedAccount() }
            .thenReturn(mapOf(UUID.randomUUID() to V5Default.slug, UUID.randomUUID() to V5Passkey.slug))
    }

    @Test
    fun `the passkey type is offered when the selected account's server has it`() =
        runTest {
            assertThat(useCase.execute(Unit).isOffered).isTrue()
        }

    @Test
    fun `the passkey type is not offered when the selected account's server lacks it`() =
        runTest {
            whenever(resourceTypeIdToSlugMappingProvider.provideMappingForSelectedAccount())
                .thenReturn(mapOf(UUID.randomUUID() to V5Default.slug))

            assertThat(useCase.execute(Unit).isOffered).isFalse()
        }

    @Test
    fun `the passkey type is not offered without a selected account`() =
        runTest {
            whenever(getSelectedAccountUseCase.execute(Unit)).thenReturn(GetSelectedAccountUseCase.Output(null))

            assertThat(useCase.execute(Unit).isOffered).isFalse()
            verify(resourceTypeIdToSlugMappingProvider, never()).provideMappingForSelectedAccount()
        }

    private companion object {
        private const val USER_ID = "user-id"
    }
}
