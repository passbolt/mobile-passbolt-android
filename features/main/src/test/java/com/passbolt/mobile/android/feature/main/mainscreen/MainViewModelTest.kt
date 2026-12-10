package com.passbolt.mobile.android.feature.main.mainscreen

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.common.datarefresh.DataRefreshStatus
import com.passbolt.mobile.android.common.datarefresh.DataRefreshTrackingFlow
import com.passbolt.mobile.android.core.autofill.AutofillInformationProvider
import com.passbolt.mobile.android.core.autofill.credentialprovider.ShouldUseCredentialProviderPicker
import com.passbolt.mobile.android.core.navigation.compose.AppNavigator
import com.passbolt.mobile.android.domain.inappreview.usecase.InAppReviewInteractor
import com.passbolt.mobile.android.entity.featureflags.FeatureFlagsModel
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.CloseChromeNativeAutofill
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.CloseCredentialProviderEncouragement
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.CredentialProviderPickerResult
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.GoToCredentialProviderSettings
import com.passbolt.mobile.android.feature.main.mainscreen.MainIntent.Resumed
import com.passbolt.mobile.android.feature.main.mainscreen.MainSideEffect.CheckForAppUpdates
import com.passbolt.mobile.android.feature.main.mainscreen.MainSideEffect.LaunchCredentialProviderPicker
import com.passbolt.mobile.android.feature.main.mainscreen.MainSideEffect.LaunchCredentialProviderSettings
import com.passbolt.mobile.android.feature.main.mainscreen.MainSideEffect.PerformFullDataRefresh
import com.passbolt.mobile.android.feature.main.mainscreen.MainSideEffect.ShowSnackbar
import com.passbolt.mobile.android.feature.main.mainscreen.MainSideEffect.TryLaunchReviewFlow
import com.passbolt.mobile.android.feature.main.mainscreen.encouragements.EncouragementsInteractor
import com.passbolt.mobile.android.featureflags.usecase.GetFeatureFlagsUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.filterIsInstance
import kotlinx.coroutines.test.UnconfinedTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever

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

private val mockInAppReviewInteractor = mock<InAppReviewInteractor>()
private val mockEncouragementsInteractor = mock<EncouragementsInteractor>()
private val mockAutofillInformationProvider = mock<AutofillInformationProvider>()
private val mockShouldUseCredentialProviderPicker = mock<ShouldUseCredentialProviderPicker>()
private val mockAppNavigator =
    mock<AppNavigator> {
        on { tabSwitchRequest } doReturn MutableSharedFlow()
    }

private val defaultFeatureFlags =
    FeatureFlagsModel(
        privacyPolicyUrl = null,
        termsAndConditionsUrl = null,
        isPreviewPasswordAvailable = false,
        areFoldersAvailable = false,
        areTagsAvailable = false,
        isTotpAvailable = false,
        isRbacAvailable = false,
        isPasswordExpiryAvailable = false,
        arePasswordPoliciesAvailable = false,
        canUpdatePasswordPolicies = false,
        isV5MetadataAvailable = false,
        isPasskeyProviderEnabled = true,
    )

private val mockGetFeatureFlagsUseCase =
    mock<GetFeatureFlagsUseCase> {
        on { execute(Unit) } doReturn GetFeatureFlagsUseCase.Output(defaultFeatureFlags)
    }

private val testMainModule =
    module {
        factory {
            MainViewModel(
                inAppReviewInteractor = mockInAppReviewInteractor,
                dataRefreshTrackingFlow = get(),
                getFeatureFlagsUseCase = mockGetFeatureFlagsUseCase,
                encouragementsInteractor = mockEncouragementsInteractor,
                autofillInformationProvider = mockAutofillInformationProvider,
                shouldUseCredentialProviderPicker = mockShouldUseCredentialProviderPicker,
                appNavigator = mockAppNavigator,
            )
        }
        singleOf(::DataRefreshTrackingFlow)
    }

@OptIn(ExperimentalCoroutinesApi::class)
class MainViewModelTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testMainModule)
        }

    private val testDispatcher = UnconfinedTestDispatcher()

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        reset(
            mockInAppReviewInteractor,
            mockEncouragementsInteractor,
            mockAutofillInformationProvider,
            mockShouldUseCredentialProviderPicker,
        )
    }

    @Test
    fun `full data refresh should start on init`() =
        runTest {
            val viewModel: MainViewModel = get()

            viewModel.sideEffect.filterIsInstance<PerformFullDataRefresh>().test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `app update check should start on init`() =
        runTest {
            val viewModel: MainViewModel = get()

            viewModel.sideEffect.filterIsInstance<CheckForAppUpdates>().test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `chrome native autofill should be shown when needed`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowChromeNativeAutofillEncouragement())
                .doReturn(true)

            val viewModel: MainViewModel = get()

            viewModel.viewState.test {
                assertThat(awaitItem().showChromeNativeAutofillDialog).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `in app review flow should be shown when needed`() =
        runTest {
            whenever(mockInAppReviewInteractor.shouldShowInAppReviewFlow())
                .doReturn(true)

            val viewModel: MainViewModel = get()

            viewModel.sideEffect.filterIsInstance<TryLaunchReviewFlow>().test {
                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `totp should be visible based on feature flag`() =
        runTest {
            mockGetFeatureFlagsUseCase.stub {
                on { execute(Unit) } doReturn
                    GetFeatureFlagsUseCase.Output(
                        FeatureFlagsModel(
                            privacyPolicyUrl = null,
                            termsAndConditionsUrl = null,
                            isPreviewPasswordAvailable = false,
                            areFoldersAvailable = true,
                            areTagsAvailable = true,
                            isTotpAvailable = true,
                            isRbacAvailable = true,
                            isPasswordExpiryAvailable = true,
                            arePasswordPoliciesAvailable = true,
                            canUpdatePasswordPolicies = true,
                            isV5MetadataAvailable = false,
                            isPasskeyProviderEnabled = true,
                        ),
                    )
            }

            val viewModel: MainViewModel = get()

            viewModel.viewState.test {
                assertThat(awaitItem().bottomNavigationModel?.isOtpTabVisible).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `bottom nav should update after data refresh completes`() =
        runTest {
            mockGetFeatureFlagsUseCase.stub {
                on { execute(Unit) } doReturn
                    GetFeatureFlagsUseCase.Output(
                        FeatureFlagsModel(
                            privacyPolicyUrl = null,
                            termsAndConditionsUrl = null,
                            isPreviewPasswordAvailable = false,
                            areFoldersAvailable = true,
                            areTagsAvailable = true,
                            isTotpAvailable = true,
                            isRbacAvailable = true,
                            isPasswordExpiryAvailable = true,
                            arePasswordPoliciesAvailable = true,
                            canUpdatePasswordPolicies = true,
                            isV5MetadataAvailable = false,
                            isPasskeyProviderEnabled = true,
                        ),
                    )
            }

            val viewModel: MainViewModel = get()
            get<DataRefreshTrackingFlow>().updateStatus(DataRefreshStatus.Idle.FinishedWithSuccess)

            viewModel.viewState.test {
                assertThat(awaitItem().bottomNavigationModel?.isOtpTabVisible).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `credential provider encouragement should be shown when needed`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)

            val viewModel: MainViewModel = get()

            viewModel.viewState.test {
                assertThat(awaitItem().showCredentialProviderDialog).isTrue()
                cancelAndIgnoreRemainingEvents()
            }
            verify(mockEncouragementsInteractor).credentialProviderEncouragementShown()
        }

    @Test
    fun `credential provider encouragement should not be shown when not needed`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(false)

            val viewModel: MainViewModel = get()

            viewModel.viewState.test {
                assertThat(awaitItem().showCredentialProviderDialog).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
            verify(mockEncouragementsInteractor, never()).credentialProviderEncouragementShown()
        }

    @Test
    fun `credential provider encouragement should wait until the chrome native autofill dialog is closed`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowChromeNativeAutofillEncouragement())
                .doReturn(true)
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)

            val viewModel: MainViewModel = get()

            viewModel.viewState.test {
                with(awaitItem()) {
                    assertThat(showChromeNativeAutofillDialog).isTrue()
                    assertThat(showCredentialProviderDialog).isFalse()
                }
                verify(mockEncouragementsInteractor, never()).credentialProviderEncouragementShown()

                viewModel.onIntent(CloseChromeNativeAutofill)

                with(expectMostRecentItem()) {
                    assertThat(showChromeNativeAutofillDialog).isFalse()
                    assertThat(showCredentialProviderDialog).isTrue()
                }
                cancelAndIgnoreRemainingEvents()
            }
            verify(mockEncouragementsInteractor).credentialProviderEncouragementShown()
        }

    @Test
    fun `closing the credential provider encouragement should hide it`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)

            val viewModel: MainViewModel = get()

            viewModel.viewState.test {
                assertThat(awaitItem().showCredentialProviderDialog).isTrue()

                viewModel.onIntent(CloseCredentialProviderEncouragement)

                assertThat(awaitItem().showCredentialProviderDialog).isFalse()
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `credential provider encouragement should present the system picker setup when the picker should be used`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)
            whenever(mockShouldUseCredentialProviderPicker.invoke())
                .doReturn(true)

            val viewModel: MainViewModel = get()

            viewModel.viewState.test {
                with(awaitItem()) {
                    assertThat(showCredentialProviderDialog).isTrue()
                    assertThat(isCredentialProviderPickerUsed).isTrue()
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `credential provider encouragement should present the provider settings setup when the picker should not be used`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)
            whenever(mockShouldUseCredentialProviderPicker.invoke())
                .doReturn(false)

            val viewModel: MainViewModel = get()

            viewModel.viewState.test {
                with(awaitItem()) {
                    assertThat(showCredentialProviderDialog).isTrue()
                    assertThat(isCredentialProviderPickerUsed).isFalse()
                }
                cancelAndIgnoreRemainingEvents()
            }
        }

    @Test
    fun `credential provider encouragement action should open the system picker when the picker should be used`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)
            whenever(mockShouldUseCredentialProviderPicker.invoke())
                .doReturn(true)

            val viewModel: MainViewModel = get()

            viewModel.sideEffect
                .filter { it is LaunchCredentialProviderPicker || it is LaunchCredentialProviderSettings }
                .test {
                    viewModel.onIntent(GoToCredentialProviderSettings)

                    assertThat(awaitItem()).isEqualTo(LaunchCredentialProviderPicker)
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `credential provider encouragement action should open the provider settings when the picker should not be used`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)
            whenever(mockShouldUseCredentialProviderPicker.invoke())
                .doReturn(false)

            val viewModel: MainViewModel = get()

            viewModel.sideEffect
                .filter { it is LaunchCredentialProviderPicker || it is LaunchCredentialProviderSettings }
                .test {
                    viewModel.onIntent(GoToCredentialProviderSettings)

                    assertThat(awaitItem()).isEqualTo(LaunchCredentialProviderSettings)
                    cancelAndIgnoreRemainingEvents()
                }
        }

    @Test
    fun `picker result with the provider enabled should hide the encouragement and show the success snackbar`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)
            whenever(mockAutofillInformationProvider.isPassboltCredentialProviderSet())
                .doReturn(true)

            val viewModel: MainViewModel = get()

            viewModel.sideEffect.filterIsInstance<ShowSnackbar>().test {
                viewModel.onIntent(CredentialProviderPickerResult(isResultOk = true))

                assertThat(awaitItem().message).isEqualTo(SnackbarType.CREDENTIAL_PROVIDER_SETUP_SUCCESS)
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(viewModel.viewState.value.showCredentialProviderDialog).isFalse()
        }

    @Test
    fun `picker result without the provider enabled should open the provider settings and keep the encouragement`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)
            whenever(mockAutofillInformationProvider.isPassboltCredentialProviderSet())
                .doReturn(false)

            val viewModel: MainViewModel = get()

            viewModel.sideEffect.filterIsInstance<LaunchCredentialProviderSettings>().test {
                viewModel.onIntent(CredentialProviderPickerResult(isResultOk = true))

                awaitItem()
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(viewModel.viewState.value.showCredentialProviderDialog).isTrue()
        }

    @Test
    fun `cancelled picker should keep the encouragement and emit nothing`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)
            whenever(mockAutofillInformationProvider.isPassboltCredentialProviderSet())
                .doReturn(false)

            val viewModel: MainViewModel = get()

            viewModel.sideEffect
                .filter { it is LaunchCredentialProviderSettings || it is LaunchCredentialProviderPicker || it is ShowSnackbar }
                .test {
                    viewModel.onIntent(CredentialProviderPickerResult(isResultOk = false))

                    expectNoEvents()
                }
            assertThat(viewModel.viewState.value.showCredentialProviderDialog).isTrue()
        }

    @Test
    fun `resume with the provider enabled should hide the encouragement and show the success snackbar`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)
            whenever(mockAutofillInformationProvider.isPassboltCredentialProviderSet())
                .doReturn(true)

            val viewModel: MainViewModel = get()

            viewModel.sideEffect.filterIsInstance<ShowSnackbar>().test {
                viewModel.onIntent(Resumed)

                assertThat(awaitItem().message).isEqualTo(SnackbarType.CREDENTIAL_PROVIDER_SETUP_SUCCESS)
                cancelAndIgnoreRemainingEvents()
            }
            assertThat(viewModel.viewState.value.showCredentialProviderDialog).isFalse()
        }

    @Test
    fun `resume without the provider enabled should keep the encouragement`() =
        runTest {
            whenever(mockEncouragementsInteractor.shouldShowCredentialProviderEncouragement())
                .doReturn(true)
            whenever(mockAutofillInformationProvider.isPassboltCredentialProviderSet())
                .doReturn(false)

            val viewModel: MainViewModel = get()

            viewModel.viewState.test {
                assertThat(awaitItem().showCredentialProviderDialog).isTrue()

                viewModel.onIntent(Resumed)

                expectNoEvents()
            }
        }
}
