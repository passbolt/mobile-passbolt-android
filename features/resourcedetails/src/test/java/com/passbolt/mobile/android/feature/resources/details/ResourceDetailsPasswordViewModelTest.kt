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
import com.passbolt.mobile.android.common.datarefresh.DataRefreshStatus.InProgress
import com.passbolt.mobile.android.common.datarefresh.DataRefreshTrackingFlow
import com.passbolt.mobile.android.domain.rbac.usecase.GetRbacRulesUseCase
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult
import com.passbolt.mobile.android.feature.resourcedetails.details.ErrorSnackbarType
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsIntent.CopyPassword
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsIntent.Initialize
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsIntent.TogglePasswordVisibility
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsSideEffect.AddToClipboard
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsSideEffect.ShowErrorSnackbar
import com.passbolt.mobile.android.feature.resourcedetails.details.ResourceDetailsViewModel
import com.passbolt.mobile.android.featureflags.usecase.GetFeatureFlagsUseCase
import com.passbolt.mobile.android.ui.RbacRuleModel.DENY
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.drop
import kotlinx.coroutines.flow.flowOf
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
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.stub
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class ResourceDetailsPasswordViewModelTest : KoinTest {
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
    fun `toggle password visibility should show password when hidden`() =
        runTest {
            val password = "secretPassword123"
            val secretPropertiesActionsInteractor: SecretPropertiesActionsInteractor = get()
            secretPropertiesActionsInteractor.stub {
                on { providePassword() } doReturn
                    flowOf(
                        SecretPropertyActionResult.Success(
                            SecretPropertiesActionsInteractor.SECRET_LABEL,
                            isSecret = true,
                            password,
                        ),
                    )
            }

            viewModel = get()
            viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))

            viewModel.viewState.drop(1).test {
                viewModel.onIntent(TogglePasswordVisibility)

                val state = awaitItem()
                assertThat(state.passwordData.isPasswordVisible).isTrue()
                assertThat(state.passwordData.password).isEqualTo(password)
            }
        }

    @Test
    fun `toggle password visibility should hide password when visible`() =
        runTest {
            val password = "secretPassword123"
            val secretPropertiesActionsInteractor: SecretPropertiesActionsInteractor = get()
            secretPropertiesActionsInteractor.stub {
                on { providePassword() } doReturn
                    flowOf(
                        SecretPropertyActionResult.Success(
                            SecretPropertiesActionsInteractor.SECRET_LABEL,
                            isSecret = true,
                            password,
                        ),
                    )
            }

            viewModel = get()
            viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))
            testScheduler.advanceUntilIdle()
            viewModel.onIntent(TogglePasswordVisibility)

            viewModel.viewState.drop(1).test {
                viewModel.onIntent(TogglePasswordVisibility)

                val state = awaitItem()
                assertThat(state.passwordData.isPasswordVisible).isFalse()
                assertThat(state.passwordData.password).isEmpty()
            }
        }

    @Test
    fun `copy password should emit add to clipboard side effect when rbac allows`() =
        runTest {
            val password = "secretPassword123"
            val secretPropertiesActionsInteractor: SecretPropertiesActionsInteractor = get()
            secretPropertiesActionsInteractor.stub {
                on { providePassword() } doReturn
                    flowOf(
                        SecretPropertyActionResult.Success(
                            SecretPropertiesActionsInteractor.SECRET_LABEL,
                            isSecret = true,
                            password,
                        ),
                    )
            }

            viewModel = get()
            viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))
            testScheduler.advanceUntilIdle()

            viewModel.sideEffect.test {
                viewModel.onIntent(CopyPassword)

                val effect = awaitItem()
                assertIs<AddToClipboard>(effect)
                assertThat(effect.value).isEqualTo(password)
                assertThat(effect.isSecret).isTrue()
            }
        }

    @Test
    fun `password decryption failure should show error snackbar`() =
        runTest {
            val secretPropertiesActionsInteractor: SecretPropertiesActionsInteractor = get()
            secretPropertiesActionsInteractor.stub {
                on { providePassword() } doReturn flowOf(SecretPropertyActionResult.DecryptionFailure())
            }

            viewModel = get()
            viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))

            viewModel.sideEffect.test {
                viewModel.onIntent(TogglePasswordVisibility)

                val effect = awaitItem()
                assertIs<ShowErrorSnackbar>(effect)
                assertThat(effect.type).isEqualTo(ErrorSnackbarType.DECRYPTION_FAILURE)
            }
        }

    @Test
    fun `copy password decryption failure should show error snackbar and copy nothing`() =
        runTest {
            val secretPropertiesActionsInteractor: SecretPropertiesActionsInteractor = get()
            secretPropertiesActionsInteractor.stub {
                on { providePassword() } doReturn flowOf(SecretPropertyActionResult.DecryptionFailure())
            }

            viewModel = get()
            viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))
            testScheduler.advanceUntilIdle()

            viewModel.sideEffect.test {
                viewModel.onIntent(CopyPassword)

                val effect = awaitItem()
                assertIs<ShowErrorSnackbar>(effect)
                assertThat(effect.type).isEqualTo(ErrorSnackbarType.DECRYPTION_FAILURE)
                expectNoEvents()
            }
        }

    @Test
    fun `password fetch failure should show error snackbar`() =
        runTest {
            val secretPropertiesActionsInteractor: SecretPropertiesActionsInteractor = get()
            secretPropertiesActionsInteractor.stub {
                on { providePassword() } doReturn flowOf(SecretPropertyActionResult.FetchFailure())
            }

            viewModel = get()
            viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))

            viewModel.sideEffect.test {
                viewModel.onIntent(TogglePasswordVisibility)

                val effect = awaitItem()
                assertIs<ShowErrorSnackbar>(effect)
                assertThat(effect.type).isEqualTo(ErrorSnackbarType.FETCH_FAILURE)
            }
        }

    @Test
    fun `password eye icon should not be shown when preview disabled by feature flag`() =
        runTest {
            val getFeatureFlagsUseCase: GetFeatureFlagsUseCase = get()
            getFeatureFlagsUseCase.stub {
                on { execute(Unit) } doReturn
                    GetFeatureFlagsUseCase.Output(
                        DEFAULT_FEATURE_FLAGS.copy(isPreviewPasswordAvailable = false),
                    )
            }

            viewModel = get()

            viewModel.viewState.drop(2).test {
                viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))
                assertThat(awaitItem().passwordData.showPasswordEyeIcon).isFalse()
            }
        }

    @Test
    fun `password eye icon should not be shown when preview disabled by rbac`() =
        runTest {
            val getRbacRulesUseCase: GetRbacRulesUseCase = get()
            getRbacRulesUseCase.stub {
                on { execute(Unit) } doReturn
                    GetRbacRulesUseCase.Output(
                        DEFAULT_RBAC.copy(passwordPreviewRule = DENY),
                    )
            }

            viewModel = get()

            viewModel.viewState.drop(2).test {
                viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))
                assertThat(awaitItem().passwordData.showPasswordEyeIcon).isFalse()
            }
        }

    @Test
    fun `password item and eye icon should be shown while data refresh is in progress`() =
        runTest {
            get<DataRefreshTrackingFlow>().updateStatus(InProgress(progress = 0.5f))

            viewModel = get()
            viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))

            viewModel.viewState.test {
                val state = awaitItem()
                assertThat(state.isRefreshing).isTrue()
                assertThat(state.passwordData.showPasswordItem).isTrue()
                assertThat(state.passwordData.showPasswordEyeIcon).isTrue()
            }
        }

    @Test
    fun `toggle password visibility should show password while data refresh is in progress`() =
        runTest {
            val password = "secretPassword123"
            val secretPropertiesActionsInteractor: SecretPropertiesActionsInteractor = get()
            secretPropertiesActionsInteractor.stub {
                on { providePassword() } doReturn
                    flowOf(
                        SecretPropertyActionResult.Success(
                            SecretPropertiesActionsInteractor.SECRET_LABEL,
                            isSecret = true,
                            password,
                        ),
                    )
            }
            get<DataRefreshTrackingFlow>().updateStatus(InProgress(progress = 0.5f))

            viewModel = get()
            viewModel.onIntent(Initialize(DEFAULT_RESOURCE_MODEL))

            viewModel.viewState.drop(1).test {
                viewModel.onIntent(TogglePasswordVisibility)

                val state = awaitItem()
                assertThat(state.isRefreshing).isTrue()
                assertThat(state.passwordData.isPasswordVisible).isTrue()
                assertThat(state.passwordData.password).isEqualTo(password)
            }
        }
}
