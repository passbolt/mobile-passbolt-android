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

import androidx.credentials.provider.BiometricPromptResult
import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.RefreshSession
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.SignIn
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.ServerUnavailable
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.SignInRequired
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionResolver
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.Initialize
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.UserAuthenticated
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PublicKeyResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.Cancel
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.NavigateToAuth
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.Signed
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.RELYING_PARTY_NOT_ALLOWED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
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
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions

@OptIn(ExperimentalCoroutinesApi::class)
class CredentialManagerViewModelSystemPromptTest : KoinTest {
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
    fun `a system prompt that did not verify the user is handed to the unlock and the authentication screen opens`() =
        runTest {
            val promptResult = mock<BiometricPromptResult>()
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry(promptResult = promptResult)) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
            }
            verify(get<SystemBiometricUnlock>()).unlock(SELECTED_ACCOUNT, promptResult)
            verifyNoInteractions(get<PasskeyAssertionSigner>())
        }

    @Test
    fun `a system prompt that verified the user signs the assertion without a screen`() =
        runTest {
            get<SystemBiometricUnlock>().stub {
                on { unlock(any(), anyOrNull()) } doReturn true
            }
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doReturn
                    Signed(RESPONSE_JSON)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
            }
            verify(get<PassphraseMemoryCache>(), never()).hasPassphrase()
        }

    @Test
    fun `a system prompt that verified the user registers the passkey without a screen`() =
        runTest {
            get<SystemBiometricUnlock>().stub {
                on { unlock(any(), anyOrNull()) } doReturn true
            }
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doReturn Registered(RESPONSE_JSON)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
            }
            verify(get<PassphraseMemoryCache>(), never()).hasPassphrase()
        }

    @Test
    fun `a system prompt that verified the user with a backend session that needs a sign in opens the session refresh`() =
        runTest {
            get<SystemBiometricUnlock>().stub {
                on { unlock(any(), anyOrNull()) } doReturn true
            }
            get<BackendSessionResolver>().stub {
                onBlocking { resolve() } doReturn SignInRequired
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(RefreshSession))
            }
            verify(get<PasskeyRegistrationInteractor>(), never()).register(any(), any())
        }

    @Test
    fun `a creation request the checks refuse is not unlocked with the system prompt cipher, which is discarded`() =
        runTest {
            get<SystemBiometricUnlock>().stub {
                on { unlock(any(), anyOrNull()) } doReturn true
            }
            get<PasskeyRegistrationInteractor>().stub {
                on { requestRefusal(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doReturn Refused(RELYING_PARTY_NOT_ALLOWED)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation(promptResult = mock())) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(RELYING_PARTY_NOT_ALLOWED))
            }
            verify(get<SystemBiometricUnlock>(), never()).unlock(any(), anyOrNull())
            verify(get<SystemBiometricUnlock>()).discardUnusedCipher()
            verifyNoInteractions(get<BackendSessionResolver>())
        }

    @Test
    fun `a system prompt that verified the user with an unavailable server fails the request`() =
        runTest {
            get<SystemBiometricUnlock>().stub {
                on { unlock(any(), anyOrNull()) } doReturn true
            }
            get<BackendSessionResolver>().stub {
                onBlocking { resolve() } doReturn ServerUnavailable
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(SECRET_FETCH_FAILURE))
            }
            verifyNoInteractions(get<PasskeyAssertionSigner>())
        }

    @Test
    fun `without a selected account the system biometric unlock is not tried and its unused cipher is discarded`() =
        runTest {
            get<GetSelectedAccountUseCase>().stub {
                on { execute(Unit) } doReturn GetSelectedAccountUseCase.Output(null)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verify(get<SystemBiometricUnlock>()).discardUnusedCipher()
            verify(get<SystemBiometricUnlock>(), never()).unlock(any(), anyOrNull())
        }

    @Test
    fun `for a passkey entry that does not resolve the system biometric unlock is not tried and its unused cipher is discarded`() =
        runTest {
            get<PasskeyCandidatesProvider>().stub {
                onBlocking { passkeyById(RESOURCE_ID) } doReturn null
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verify(get<SystemBiometricUnlock>()).discardUnusedCipher()
            verify(get<SystemBiometricUnlock>(), never()).unlock(any(), anyOrNull())
        }

    @Test
    fun `a verification arriving after a system prompt started the ceremony is ignored`() =
        runTest {
            get<SystemBiometricUnlock>().stub {
                on { unlock(any(), anyOrNull()) } doReturn true
            }
            val signerWorking = CompletableDeferred<Unit>()
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    signerWorking.await()
                    Signed(RESPONSE_JSON)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                advanceUntilIdle()
                viewModel.onIntent(UserAuthenticated)
                expectNoEvents()
                signerWorking.complete(Unit)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
            }
            verify(get<PasskeyAssertionSigner>()).sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `the progress dialog shows while a system prompt ceremony runs and hides before the response is returned`() =
        runTest {
            get<SystemBiometricUnlock>().stub {
                on { unlock(any(), anyOrNull()) } doReturn true
            }
            val registrarWorking = CompletableDeferred<Unit>()
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    registrarWorking.await()
                    Registered(RESPONSE_JSON)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.viewState.test {
                assertThat(awaitItem().showProgress).isFalse()
                viewModel.onIntent(Initialize)
                assertThat(awaitItem().showProgress).isTrue()
                registrarWorking.complete(Unit)
                assertThat(awaitItem().showProgress).isFalse()
            }
        }
}
