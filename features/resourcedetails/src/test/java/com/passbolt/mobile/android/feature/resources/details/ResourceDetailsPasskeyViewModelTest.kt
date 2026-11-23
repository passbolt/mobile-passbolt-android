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

package com.passbolt.mobile.android.feature.resources.details

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsIntent.Initialize
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get

@OptIn(ExperimentalCoroutinesApi::class)
class ResourceDetailsPasskeyViewModelTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testModule)
        }

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: ResourceDetailsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        getKoin().setupDefaultMocks()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `passkey resource shows the passkey section and no secret section`() =
        runTest {
            viewModel = get()
            viewModel.onIntent(Initialize(PASSKEY_RESOURCE_MODEL))
            testScheduler.advanceUntilIdle()

            viewModel.viewState.test {
                val state = awaitItem()
                assertThat(state.showPasskeySection).isTrue()
                assertThat(state.showPasswordSection).isFalse()
                assertThat(state.passwordData.showPasswordItem).isFalse()
                assertThat(state.totpData.showTotpSection).isFalse()
                assertThat(state.noteData.showNoteSection).isFalse()
                assertThat(state.pinCodeData.showPinCodeSection).isFalse()
                assertThat(state.customFieldsData.showCustomFieldsSection).isFalse()
                assertThat(state.metadataData.showMetadataDescriptionItem).isTrue()
            }
        }

    @Test
    fun `passkey section replaces the password section from the first state after initialize`() =
        runTest {
            viewModel = get()

            viewModel.viewState.drop(1).test {
                viewModel.onIntent(Initialize(PASSKEY_RESOURCE_MODEL))

                val state = awaitItem()
                assertThat(state.showPasskeySection).isTrue()
                assertThat(state.showPasswordSection).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `password resource does not show the passkey section`() =
        runTest {
            viewModel = get()
            viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))
            testScheduler.advanceUntilIdle()

            viewModel.viewState.test {
                val state = awaitItem()
                assertThat(state.showPasskeySection).isFalse()
                assertThat(state.showPasswordSection).isTrue()
                assertThat(state.passwordData.showPasswordItem).isTrue()
            }
        }
}
