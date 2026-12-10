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

package com.passbolt.mobile.android.feature.credentialmanager.picker

import androidx.credentials.CreateCredentialRequest
import androidx.credentials.CredentialOption
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.mvp.authentication.SessionRefreshTrackingFlow
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.RefreshPassphrase
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.SignIn
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.ServerUnavailable
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionResolver
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentityResolver
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.AuthenticationDismissed
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.Initialize
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.MfaClosed
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.UserAuthenticated
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordSavedResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.Cancel
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.NavigateToAuth
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_MISSING
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveRefused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveTypeNoLongerOffered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.Saved
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.Selected
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.SelectionNoLongerMatching
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.SelectionRefused
import kotlinx.coroutines.CompletableDeferred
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
import org.koin.core.parameter.parametersOf
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doSuspendableAnswer
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@OptIn(ExperimentalCoroutinesApi::class)
class CredentialManagerViewModelPasswordTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testModule)
        }

    private val testDispatcher = StandardTestDispatcher()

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
    fun `a password entry that no longer matches the request cancels before any verification`() =
        runTest {
            get<PasswordSelectionInteractor>().stub {
                onBlocking { isSelectable(RESOURCE_ID, ALLOWED_USER_NAMES, DEFAULT_CALLER_IDENTITY) } doReturn false
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verify(get<SystemBiometricUnlock>()).discardUnusedCipher()
            verify(get<SystemBiometricUnlock>(), never()).unlock(any(), anyOrNull())
            verify(get<PasswordSelectionInteractor>(), never()).select(any(), any(), any())
        }

    @Test
    fun `a password entry without a password option cancels before any verification`() =
        runTest {
            val viewModel: CredentialManagerViewModel =
                get { parametersOf(passwordEntry(options = listOf(mock<CredentialOption>()))) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verifyNoInteractions(get<PasswordSelectionInteractor>())
        }

    @Test
    fun `a password entry from a caller that cannot be identified cancels before any verification`() =
        runTest {
            get<CallerIdentityResolver>().stub {
                on { resolve(any()) } doReturn null
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verifyNoInteractions(get<PasswordSelectionInteractor>())
        }

    @Test
    fun `a password entry that still matches opens the passphrase refresh when the passphrase is cached`() =
        runTest {
            get<PassphraseMemoryCache>().stub {
                on { hasPassphrase() } doReturn true
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(RefreshPassphrase))
            }
            verify(get<PasswordSelectionInteractor>(), never()).select(any(), any(), any())
            verify(get<PasskeyCandidatesProvider>(), never()).passkeyById(any())
        }

    @Test
    fun `a password creation opens the authentication screen without matching a password`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
            }
            verifyNoInteractions(get<PasswordSelectionInteractor>(), get<PasswordSaveInteractor>())
        }

    @Test
    fun `an unavailable server fails a password entry with the fetch failure before any verification`() =
        runTest {
            get<PassphraseMemoryCache>().stub {
                on { hasPassphrase() } doReturn true
            }
            get<BackendSessionResolver>().stub {
                onBlocking { resolve() } doReturn ServerUnavailable
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSWORD_FETCH_FAILURE))
            }
            verify(get<PasswordSelectionInteractor>(), never()).select(any(), any(), any())
        }

    @Test
    fun `an unavailable server fails a password creation with the save failure before any verification`() =
        runTest {
            get<PassphraseMemoryCache>().stub {
                on { hasPassphrase() } doReturn true
            }
            get<BackendSessionResolver>().stub {
                onBlocking { resolve() } doReturn ServerUnavailable
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSWORD_SAVE_FAILED))
            }
            verifyNoInteractions(get<PasswordSaveInteractor>())
        }

    @Test
    fun `a verified user with a password entry hands it and the caller identity to the selection and returns the password`() =
        runTest {
            get<PasswordSelectionInteractor>().stub {
                onBlocking { select(RESOURCE_ID, ALLOWED_USER_NAMES, DEFAULT_CALLER_IDENTITY) } doReturn
                    Selected(PASSWORD_USER_NAME, USER_PASSWORD)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
                viewModel.onIntent(UserAuthenticated)
                val response = (awaitItem() as ReturnResponse).response as PasswordResponse
                assertThat(response.userName).isEqualTo(PASSWORD_USER_NAME)
                assertThat(response.password).isEqualTo(USER_PASSWORD)
            }
            verifyNoInteractions(get<PasswordSaveInteractor>(), get<PasskeyAssertionSigner>())
        }

    @Test
    fun `a system prompt that verified the user returns the password without a screen`() =
        runTest {
            get<SystemBiometricUnlock>().stub {
                on { unlock(any(), anyOrNull()) } doReturn true
            }
            get<PasswordSelectionInteractor>().stub {
                onBlocking { select(RESOURCE_ID, ALLOWED_USER_NAMES, DEFAULT_CALLER_IDENTITY) } doReturn
                    Selected(PASSWORD_USER_NAME, USER_PASSWORD)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                val response = (awaitItem() as ReturnResponse).response as PasswordResponse
                assertThat(response.password).isEqualTo(USER_PASSWORD)
            }
            verify(get<PassphraseMemoryCache>(), never()).hasPassphrase()
        }

    @Test
    fun `a selection that is refused returns its failure`() =
        runTest {
            get<PasswordSelectionInteractor>().stub {
                onBlocking { select(RESOURCE_ID, ALLOWED_USER_NAMES, DEFAULT_CALLER_IDENTITY) } doReturn
                    SelectionRefused(PASSWORD_MISSING)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSWORD_MISSING))
            }
        }

    @Test
    fun `a password that no longer matches the get request after the verification cancels`() =
        runTest {
            get<PasswordSelectionInteractor>().stub {
                onBlocking { select(RESOURCE_ID, ALLOWED_USER_NAMES, DEFAULT_CALLER_IDENTITY) } doReturn
                    SelectionNoLongerMatching
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `a get request without a password option cancels without consulting the selection`() =
        runTest {
            val viewModel: CredentialManagerViewModel =
                get { parametersOf(passwordEntry(options = listOf(mock<CredentialOption>()))) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verifyNoInteractions(get<PasswordSelectionInteractor>())
        }

    @Test
    fun `an unexpected selection failure cancels`() =
        runTest {
            get<PasswordSelectionInteractor>().stub {
                onBlocking { select(RESOURCE_ID, ALLOWED_USER_NAMES, DEFAULT_CALLER_IDENTITY) } doThrow
                    IllegalStateException("unexpected")
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `the progress dialog shows while the password is selected and hides before it is returned`() =
        runTest {
            val selectionWorking = CompletableDeferred<Unit>()
            get<PasswordSelectionInteractor>().stub {
                onBlocking { select(RESOURCE_ID, ALLOWED_USER_NAMES, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    selectionWorking.await()
                    Selected(PASSWORD_USER_NAME, USER_PASSWORD)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.viewState.test {
                assertThat(awaitItem().showProgress).isFalse()
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem().showProgress).isTrue()
                selectionWorking.complete(Unit)
                assertThat(awaitItem().showProgress).isFalse()
            }
        }

    @Test
    fun `a closed MFA dialog during a selection fails with the fetch failure and abandons the refresh`() =
        runTest {
            val selectionWorking = CompletableDeferred<Unit>()
            get<PasswordSelectionInteractor>().stub {
                onBlocking { select(RESOURCE_ID, ALLOWED_USER_NAMES, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    selectionWorking.await()
                    Selected(PASSWORD_USER_NAME, USER_PASSWORD)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(MfaClosed)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSWORD_FETCH_FAILURE))
                selectionWorking.complete(Unit)
                advanceUntilIdle()
                expectNoEvents()
            }
            assertThat(viewModel.viewState.value.showProgress).isFalse()
            verify(get<SessionRefreshTrackingFlow>()).notifySessionRefreshAbandoned()
        }

    @Test
    fun `a verified user saving a password hands it and the caller identity to the save and returns the confirmation`() =
        runTest {
            get<PasswordSaveInteractor>().stub {
                onBlocking { save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY) } doReturn Saved
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PasswordSavedResponse))
            }
            verifyNoInteractions(get<PasskeyRegistrationInteractor>())
        }

    @Test
    fun `a save that is refused returns its failure`() =
        runTest {
            get<PasswordSaveInteractor>().stub {
                onBlocking { save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY) } doReturn
                    SaveRefused(PASSWORD_SAVE_FAILED)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSWORD_SAVE_FAILED))
            }
        }

    @Test
    fun `a password type that is no longer offered cancels`() =
        runTest {
            get<PasswordSaveInteractor>().stub {
                onBlocking { save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY) } doReturn
                    SaveTypeNoLongerOffered
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `a creation request that is not a password request cancels without consulting the save`() =
        runTest {
            val viewModel: CredentialManagerViewModel =
                get { parametersOf(passwordCreation(callingCredentialRequest = mock<CreateCredentialRequest>())) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verifyNoInteractions(get<PasswordSaveInteractor>())
        }

    @Test
    fun `a caller of a password creation that cannot be identified cancels without consulting the save`() =
        runTest {
            get<CallerIdentityResolver>().stub {
                on { resolve(any()) } doReturn null
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verifyNoInteractions(get<PasswordSaveInteractor>())
        }

    @Test
    fun `an unexpected save failure cancels`() =
        runTest {
            get<PasswordSaveInteractor>().stub {
                onBlocking { save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY) } doThrow
                    IllegalStateException("unexpected")
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `the progress dialog shows while the password is saved and hides before the confirmation is returned`() =
        runTest {
            val saveWorking = CompletableDeferred<Unit>()
            get<PasswordSaveInteractor>().stub {
                onBlocking { save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    saveWorking.await()
                    Saved
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.viewState.test {
                assertThat(awaitItem().showProgress).isFalse()
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem().showProgress).isTrue()
                saveWorking.complete(Unit)
                assertThat(awaitItem().showProgress).isFalse()
            }
        }

    @Test
    fun `a repeated verification while the save runs is ignored`() =
        runTest {
            val saveWorking = CompletableDeferred<Unit>()
            get<PasswordSaveInteractor>().stub {
                onBlocking { save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    saveWorking.await()
                    Saved
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(UserAuthenticated)
                expectNoEvents()
                saveWorking.complete(Unit)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PasswordSavedResponse))
            }
            verify(get<PasswordSaveInteractor>()).save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `a dismissed re-authentication during the save cancels, hides the progress and abandons the refresh`() =
        runTest {
            val saveWorking = CompletableDeferred<Unit>()
            get<PasswordSaveInteractor>().stub {
                onBlocking { save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    saveWorking.await()
                    Saved
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(AuthenticationDismissed)
                assertThat(awaitItem()).isEqualTo(Cancel)
                saveWorking.complete(Unit)
                advanceUntilIdle()
                expectNoEvents()
            }
            assertThat(viewModel.viewState.value.showProgress).isFalse()
            verify(get<SessionRefreshTrackingFlow>()).notifySessionRefreshAbandoned()
        }

    @Test
    fun `a closed MFA dialog during a save fails with the save failure and abandons the refresh`() =
        runTest {
            val saveWorking = CompletableDeferred<Unit>()
            get<PasswordSaveInteractor>().stub {
                onBlocking { save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    saveWorking.await()
                    Saved
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(MfaClosed)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSWORD_SAVE_FAILED))
                saveWorking.complete(Unit)
                advanceUntilIdle()
                expectNoEvents()
            }
            assertThat(viewModel.viewState.value.showProgress).isFalse()
            verify(get<SessionRefreshTrackingFlow>()).notifySessionRefreshAbandoned()
        }

    @Test
    fun `dismissing the authentication screen of a password request cancels`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
                viewModel.onIntent(AuthenticationDismissed)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verify(get<SessionRefreshTrackingFlow>(), never()).notifySessionRefreshAbandoned()
        }
}
