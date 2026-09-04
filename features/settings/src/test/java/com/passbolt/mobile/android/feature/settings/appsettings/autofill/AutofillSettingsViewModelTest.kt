package com.passbolt.mobile.android.feature.settings.appsettings.autofill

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
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.autofill.AutofillInformationProvider
import com.passbolt.mobile.android.core.autofill.AutofillInformationProvider.ChromeNativeAutofillStatus.DISABLED
import com.passbolt.mobile.android.core.autofill.AutofillInformationProvider.ChromeNativeAutofillStatus.NOT_SUPPORTED
import com.passbolt.mobile.android.core.autofill.credentialprovider.ShouldUseCredentialProviderPicker
import com.passbolt.mobile.android.domain.preferences.PreferencesDefaults
import com.passbolt.mobile.android.domain.preferences.usecase.GetGlobalPreferencesUseCase
import com.passbolt.mobile.android.domain.preferences.usecase.UpdateGlobalPreferencesUseCase
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillScreenSideEffect.NavigateToAccessibilityPoliciesConsent
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillScreenSideEffect.NavigateToAutofillEnabled
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillScreenSideEffect.NavigateToChromeNativeAutofill
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillScreenSideEffect.NavigateToEncourageAccessibilityAutofill
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillScreenSideEffect.NavigateToEncourageNativeAutofill
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillScreenSideEffect.OpenCredentialProviderPicker
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillScreenSideEffect.OpenCredentialProviderSettings
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillSettingsIntent.CredentialProviderPickerResult
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillSettingsIntent.ToggleAccessibilityAutofill
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillSettingsIntent.ToggleChromeNativeAutofill
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillSettingsIntent.ToggleCredentialProvider
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillSettingsIntent.ToggleNativeAutofill
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillSettingsIntent.UpdateAutofillState
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillSettingsViewModel
import com.passbolt.mobile.android.ui.GlobalPreferencesUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.mockito.Mockito.mock
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.whenever
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalCoroutinesApi::class)
class AutofillSettingsViewModelTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                listOf(
                    module {
                        single { mock<AutofillInformationProvider>() }
                        single { mock<ShouldUseCredentialProviderPicker>() }
                        single { mock<GetGlobalPreferencesUseCase>() }
                        single { mock<UpdateGlobalPreferencesUseCase>() }
                        factoryOf(::AutofillSettingsViewModel)
                    },
                ),
            )
        }

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var viewModel: AutofillSettingsViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        // The view model reads the "copy TOTP on autofill" preference on init;
        // tests that care about preferences override this stub.
        whenever(get<GetGlobalPreferencesUseCase>().execute(Unit)) doReturn
            GlobalPreferencesUiModel(
                areDebugLogsEnabled = false,
                debugLogFileCreationDateTime = null,
                isHideRootDialogEnabled = false,
                isAuthRequiredOnEveryEntry = false,
                debugLogLastAppVersion = null,
                apiFetchPageSize = PreferencesDefaults.API_FETCH_PAGE_SIZE,
                isApiFetchPageSizeManuallySet = false,
                accessibilityPoliciesConsentGiven = false,
                deprecatedOsWarningHiddenForSdk = null,
                isLocalNetworkPermissionDialogHidden = false,
                isCopyTotpOnAutofillEnabled = false,
            )
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `initial state should be correct for disabled settings`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn false
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn false
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn DISABLED

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isNativeAutofillChecked).isFalse()
            assertThat(state.isAccessibilityAutofillChecked).isFalse()
            assertThat(state.isChromeNativeAutofillEnabled).isTrue()
            assertThat(state.isChromeNativeAutofillChecked).isFalse()
        }

    @Test
    fun `chrome native autofill should be disabled if not supported`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn false
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn false
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isNativeAutofillChecked).isFalse()
            assertThat(state.isAccessibilityAutofillChecked).isFalse()
            assertThat(state.isChromeNativeAutofillEnabled).isFalse()
            assertThat(state.isChromeNativeAutofillChecked).isFalse()
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `when native autofill enabled a click should navigate to autofill enabled`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isNativeAutofillChecked).isTrue()

            viewModel.sideEffect.test {
                viewModel.onIntent(ToggleNativeAutofill)

                assertThat(awaitItem()).isEqualTo(NavigateToAutofillEnabled)
            }
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `when native autofill disabled a click should navigate to encourage dialog and refresh state after enabling`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn false
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isNativeAutofillChecked).isFalse()

            viewModel.sideEffect.test {
                viewModel.onIntent(ToggleNativeAutofill)

                assertThat(awaitItem()).isEqualTo(NavigateToEncourageNativeAutofill)
            }

            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            viewModel.onIntent(UpdateAutofillState)

            assertThat(viewModel.viewState.value.isNativeAutofillChecked).isTrue()
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `when chrome native autofill disabled a click should trigger chrome settings deeplink`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn DISABLED

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isChromeNativeAutofillChecked).isFalse()
            assertThat(state.isChromeNativeAutofillEnabled).isTrue()

            viewModel.sideEffect.test {
                viewModel.onIntent(ToggleChromeNativeAutofill)

                assertThat(awaitItem()).isEqualTo(NavigateToChromeNativeAutofill)
            }
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `when accessibility autofill disabled a click should navigate to encourage accessibility`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            val getGlobalPreferencesUseCase: GetGlobalPreferencesUseCase = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn DISABLED
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(getGlobalPreferencesUseCase.execute(Unit)) doReturn
                GlobalPreferencesUiModel(
                    areDebugLogsEnabled = false,
                    debugLogFileCreationDateTime = null,
                    isHideRootDialogEnabled = true,
                    isAuthRequiredOnEveryEntry = true,
                    debugLogLastAppVersion = null,
                    apiFetchPageSize = PreferencesDefaults.API_FETCH_PAGE_SIZE,
                    isApiFetchPageSizeManuallySet = false,
                    accessibilityPoliciesConsentGiven = true,
                    deprecatedOsWarningHiddenForSdk = null,
                    isLocalNetworkPermissionDialogHidden = false,
                    isCopyTotpOnAutofillEnabled = false,
                )

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isAccessibilityAutofillChecked).isFalse()

            viewModel.sideEffect.test {
                viewModel.onIntent(ToggleAccessibilityAutofill)

                assertThat(awaitItem()).isEqualTo(NavigateToEncourageAccessibilityAutofill)
            }
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `when consent not given a click should navigate to consent screen`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            val getGlobalPreferencesUseCase: GetGlobalPreferencesUseCase = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn DISABLED
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(getGlobalPreferencesUseCase.execute(Unit)) doReturn
                GlobalPreferencesUiModel(
                    areDebugLogsEnabled = false,
                    debugLogFileCreationDateTime = null,
                    isHideRootDialogEnabled = true,
                    isAuthRequiredOnEveryEntry = true,
                    debugLogLastAppVersion = null,
                    apiFetchPageSize = PreferencesDefaults.API_FETCH_PAGE_SIZE,
                    isApiFetchPageSizeManuallySet = false,
                    accessibilityPoliciesConsentGiven = false,
                    deprecatedOsWarningHiddenForSdk = null,
                    isLocalNetworkPermissionDialogHidden = false,
                    isCopyTotpOnAutofillEnabled = false,
                )

            viewModel = get()

            viewModel.sideEffect.test {
                viewModel.onIntent(ToggleAccessibilityAutofill)

                assertThat(awaitItem()).isEqualTo(NavigateToAccessibilityPoliciesConsent)
            }
        }

    @Test
    fun `autofill conflict should be detected when both native and accessibility autofill are enabled`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn true
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isNativeAutofillChecked).isTrue()
            assertThat(state.isAccessibilityAutofillChecked).isTrue()
            assertThat(state.isAutofillConflictDetected).isTrue()
        }

    @Test
    fun `autofill conflict should not be detected when only native autofill is enabled`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isNativeAutofillChecked).isTrue()
            assertThat(state.isAccessibilityAutofillChecked).isFalse()
            assertThat(state.isAutofillConflictDetected).isFalse()
        }

    @Test
    fun `autofill conflict should not be detected when only accessibility autofill is enabled`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn false
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn true
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isNativeAutofillChecked).isFalse()
            assertThat(state.isAccessibilityAutofillChecked).isTrue()
            assertThat(state.isAutofillConflictDetected).isFalse()
        }

    @Test
    fun `autofill conflict should not be detected when no autofill is enabled`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn false
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isNativeAutofillChecked).isFalse()
            assertThat(state.isAccessibilityAutofillChecked).isFalse()
            assertThat(state.isAutofillConflictDetected).isFalse()
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `autofill conflict state should update after enabling accessibility autofill`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn false
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED

            viewModel = get()

            assertThat(viewModel.viewState.value.isAutofillConflictDetected).isFalse()

            whenever(autofillInformationProvider.isAccessibilityAutofillSetup()) doReturn true
            viewModel.onIntent(UpdateAutofillState)

            assertThat(viewModel.viewState.value.isAutofillConflictDetected).isTrue()
        }

    @Test
    fun `credential provider should be checked when supported and set`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn true

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isCredentialProviderSupported).isTrue()
            assertThat(state.isCredentialProviderChecked).isTrue()
        }

    @Test
    fun `credential provider should be unchecked when supported and not set`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn false

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isCredentialProviderSupported).isTrue()
            assertThat(state.isCredentialProviderChecked).isFalse()
        }

    @Test
    fun `credential provider should be unchecked and disabled when not supported`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn false
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn true

            viewModel = get()

            val state = viewModel.viewState.value

            assertThat(state.isCredentialProviderSupported).isFalse()
            assertThat(state.isCredentialProviderChecked).isFalse()
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `a click on an unchecked credential provider should open the system credential picker when the picker should be used`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            val shouldUseCredentialProviderPicker: ShouldUseCredentialProviderPicker = get()
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn false
            whenever(shouldUseCredentialProviderPicker.invoke()) doReturn true

            viewModel = get()

            viewModel.sideEffect.test {
                viewModel.onIntent(ToggleCredentialProvider)

                assertThat(awaitItem()).isEqualTo(OpenCredentialProviderPicker)
            }
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `a click on an unchecked credential provider should open the provider settings when the picker should not be used`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            val shouldUseCredentialProviderPicker: ShouldUseCredentialProviderPicker = get()
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn false
            whenever(shouldUseCredentialProviderPicker.invoke()) doReturn false

            viewModel = get()

            viewModel.sideEffect.test {
                viewModel.onIntent(ToggleCredentialProvider)

                assertThat(awaitItem()).isEqualTo(OpenCredentialProviderSettings)
            }
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `a click on an enabled credential provider should open the credential provider settings`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            val shouldUseCredentialProviderPicker: ShouldUseCredentialProviderPicker = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn true
            whenever(shouldUseCredentialProviderPicker.invoke()) doReturn true

            viewModel = get()

            viewModel.sideEffect.test {
                viewModel.onIntent(ToggleCredentialProvider)

                assertThat(awaitItem()).isEqualTo(OpenCredentialProviderSettings)
            }
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `a picker result without the provider enabled should open the credential provider settings`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn false

            viewModel = get()

            viewModel.sideEffect.test {
                viewModel.onIntent(CredentialProviderPickerResult(isResultOk = true))

                assertThat(awaitItem()).isEqualTo(OpenCredentialProviderSettings)
            }
            assertThat(viewModel.viewState.value.isCredentialProviderChecked).isFalse()
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `a picker result with the provider enabled should refresh the state and emit nothing`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn false

            viewModel = get()
            assertThat(viewModel.viewState.value.isCredentialProviderChecked).isFalse()
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn true

            viewModel.sideEffect.test {
                viewModel.onIntent(CredentialProviderPickerResult(isResultOk = true))
                advanceUntilIdle()

                expectNoEvents()
            }
            assertThat(viewModel.viewState.value.isCredentialProviderChecked).isTrue()
        }

    @OptIn(ExperimentalTime::class)
    @Test
    fun `a cancelled picker should emit nothing`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.isAutofillServiceSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltAutofillServiceSet()) doReturn true
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn false

            viewModel = get()

            viewModel.sideEffect.test {
                viewModel.onIntent(CredentialProviderPickerResult(isResultOk = false))
                advanceUntilIdle()

                expectNoEvents()
            }
            assertThat(viewModel.viewState.value.isCredentialProviderChecked).isFalse()
        }

    @Test
    fun `credential provider state should refresh after enabling in system settings`() =
        runTest {
            val autofillInformationProvider: AutofillInformationProvider = get()
            whenever(autofillInformationProvider.getChromeNativeAutofillStatus()) doReturn NOT_SUPPORTED
            whenever(autofillInformationProvider.isCredentialProviderSupported()) doReturn true
            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn false

            viewModel = get()

            assertThat(viewModel.viewState.value.isCredentialProviderChecked).isFalse()

            whenever(autofillInformationProvider.isPassboltCredentialProviderSet()) doReturn true
            viewModel.onIntent(UpdateAutofillState)

            assertThat(viewModel.viewState.value.isCredentialProviderChecked).isTrue()
        }
}
