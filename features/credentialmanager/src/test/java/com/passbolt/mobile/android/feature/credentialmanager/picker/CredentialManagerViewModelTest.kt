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
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.RefreshSession
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.SignIn
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.ServerUnavailable
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.SignInRequired
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionResolver
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentityResolver
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.AuthenticationDismissed
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.Initialize
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.MfaClosed
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.UserAuthenticated
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PublicKeyResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.Cancel
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.NavigateToAuth
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.NoLongerMatching
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.Signed
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.OWN_SERVER_REFUSED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.RELYING_PARTY_NOT_ALLOWED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.MalformedRequest
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.TypeNoLongerOffered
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
class CredentialManagerViewModelTest : KoinTest {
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
    fun `initial state shows no progress`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.viewState.test {
                assertThat(awaitItem().showProgress).isFalse()
            }
        }

    @Test
    fun `no selected account cancels`() =
        runTest {
            get<GetSelectedAccountUseCase>().stub {
                on { execute(Unit) } doReturn GetSelectedAccountUseCase.Output(null)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `a passkey entry that does not resolve to a local passkey cancels`() =
        runTest {
            get<PasskeyCandidatesProvider>().stub {
                onBlocking { passkeyById(RESOURCE_ID) } doReturn null
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `a passkey entry opens the passphrase refresh when the passphrase is cached`() =
        runTest {
            get<PassphraseMemoryCache>().stub {
                on { hasPassphrase() } doReturn true
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(RefreshPassphrase))
            }
        }

    @Test
    fun `a passkey entry opens the sign in when the passphrase is not cached without resolving the backend session`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
            }
            verifyNoInteractions(get<BackendSessionResolver>())
        }

    @Test
    fun `a cached passphrase with a backend session that needs a sign in opens the session refresh`() =
        runTest {
            get<PassphraseMemoryCache>().stub {
                on { hasPassphrase() } doReturn true
            }
            get<BackendSessionResolver>().stub {
                onBlocking { resolve() } doReturn SignInRequired
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(RefreshSession))
            }
        }

    @Test
    fun `a cached passphrase with an unavailable server fails a creation before any verification`() =
        runTest {
            get<PassphraseMemoryCache>().stub {
                on { hasPassphrase() } doReturn true
            }
            get<BackendSessionResolver>().stub {
                onBlocking { resolve() } doReturn ServerUnavailable
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSKEY_SAVE_FAILED))
            }
            verify(get<PasskeyRegistrationInteractor>(), never()).register(any(), any())
        }

    @Test
    fun `a creation request the checks refuse fails before the vault is unlocked and before any verification`() =
        runTest {
            get<PasskeyRegistrationInteractor>().stub {
                on { requestRefusal(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doReturn Refused(RELYING_PARTY_NOT_ALLOWED)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(RELYING_PARTY_NOT_ALLOWED))
            }
            verify(get<SystemBiometricUnlock>()).discardUnusedCipher()
            verify(get<SystemBiometricUnlock>(), never()).unlock(any(), anyOrNull())
            verifyNoInteractions(get<PassphraseMemoryCache>(), get<BackendSessionResolver>())
            verify(get<PasskeyRegistrationInteractor>(), never()).register(any(), any())
        }

    @Test
    fun `a malformed creation request cancels before the vault is unlocked`() =
        runTest {
            get<PasskeyRegistrationInteractor>().stub {
                on { requestRefusal(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doReturn MalformedRequest
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verify(get<SystemBiometricUnlock>(), never()).unlock(any(), anyOrNull())
        }

    @Test
    fun `a creation request the checks accept goes on to the verification`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
            }
            verify(get<PasskeyRegistrationInteractor>()).requestRefusal(REQUEST_JSON, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `a cached passphrase with an unavailable server fails a passkey entry with the fetch failure before any verification`() =
        runTest {
            get<PassphraseMemoryCache>().stub {
                on { hasPassphrase() } doReturn true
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
    fun `a passkey creation opens the authentication screen without resolving a passkey`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
            }
            verify(get<PasskeyCandidatesProvider>(), never()).passkeyById(any())
        }

    @Test
    fun `initialize opens the authentication screen once`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
                viewModel.onIntent(Initialize)
                advanceUntilIdle()
                expectNoEvents()
            }
        }

    @Test
    fun `dismissing the authentication screen cancels`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
                viewModel.onIntent(AuthenticationDismissed)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verify(get<SessionRefreshTrackingFlow>(), never()).notifySessionRefreshAbandoned()
        }

    @Test
    fun `a verified user with a passkey entry hands the entry and the caller identity to the signer and returns the assertion`() =
        runTest {
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doReturn
                    Signed(RESPONSE_JSON)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
            }
            verifyNoInteractions(get<PasskeyRegistrationInteractor>())
        }

    @Test
    fun `an assertion the signer refuses returns its failure`() =
        runTest {
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doReturn
                    PasskeyAssertion.Refused(SECRET_FETCH_FAILURE)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(SECRET_FETCH_FAILURE))
            }
        }

    @Test
    fun `a passkey that no longer matches the get request cancels`() =
        runTest {
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doReturn
                    NoLongerMatching
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `a malformed get request cancels`() =
        runTest {
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doReturn
                    PasskeyAssertion.MalformedRequest
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `a get request without a passkey option cancels without consulting the signer`() =
        runTest {
            val viewModel: CredentialManagerViewModel =
                get { parametersOf(passkeyEntry(options = listOf(mock<CredentialOption>()))) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verifyNoInteractions(get<PasskeyAssertionSigner>())
        }

    @Test
    fun `a caller of a get request that cannot be identified cancels without consulting the signer`() =
        runTest {
            get<CallerIdentityResolver>().stub {
                on { resolve(any()) } doReturn null
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verifyNoInteractions(get<PasskeyAssertionSigner>())
        }

    @Test
    fun `an unexpected assertion failure cancels`() =
        runTest {
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doThrow
                    IllegalStateException("unexpected")
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `the progress dialog shows while the signer works and hides before the assertion is returned`() =
        runTest {
            val signerWorking = CompletableDeferred<Unit>()
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    signerWorking.await()
                    Signed(RESPONSE_JSON)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.viewState.test {
                assertThat(awaitItem().showProgress).isFalse()
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem().showProgress).isTrue()
                signerWorking.complete(Unit)
                assertThat(awaitItem().showProgress).isFalse()
            }
        }

    @Test
    fun `a repeated verification while the assertion runs is ignored`() =
        runTest {
            val signerWorking = CompletableDeferred<Unit>()
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    signerWorking.await()
                    Signed(RESPONSE_JSON)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(UserAuthenticated)
                expectNoEvents()
                signerWorking.complete(Unit)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
            }
            verify(get<PasskeyAssertionSigner>()).sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `a verified user creating a passkey hands the request and the caller identity to the registrar and returns the response`() =
        runTest {
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doReturn Registered(RESPONSE_JSON)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
            }
        }

    @Test
    fun `a registration the registrar refuses returns its failure`() =
        runTest {
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doReturn Refused(OWN_SERVER_REFUSED)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(OWN_SERVER_REFUSED))
            }
        }

    @Test
    fun `a malformed creation request cancels`() =
        runTest {
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doReturn MalformedRequest
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `a creation request that is not a passkey request cancels without consulting the registrar`() =
        runTest {
            val viewModel: CredentialManagerViewModel =
                get { parametersOf(passkeyCreation(callingCredentialRequest = mock<CreateCredentialRequest>())) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verifyNoInteractions(get<PasskeyRegistrationInteractor>())
        }

    @Test
    fun `a caller that cannot be identified cancels without consulting the registrar`() =
        runTest {
            get<CallerIdentityResolver>().stub {
                on { resolve(any()) } doReturn null
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
            verifyNoInteractions(get<PasskeyRegistrationInteractor>())
        }

    @Test
    fun `an unexpected registration failure cancels`() =
        runTest {
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doThrow IllegalStateException("unexpected")
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `the progress dialog shows while the registrar works and hides before the response is returned`() =
        runTest {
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
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem().showProgress).isTrue()
                registrarWorking.complete(Unit)
                assertThat(awaitItem().showProgress).isFalse()
            }
        }

    @Test
    fun `a repeated verification while the ceremony runs is ignored`() =
        runTest {
            val registrarWorking = CompletableDeferred<Unit>()
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    registrarWorking.await()
                    Registered(RESPONSE_JSON)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(UserAuthenticated)
                expectNoEvents()
                registrarWorking.complete(Unit)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
            }
            verify(get<PasskeyRegistrationInteractor>()).register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `a passkey type that is no longer offered cancels`() =
        runTest {
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doReturn TypeNoLongerOffered
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }
        }

    @Test
    fun `a dismissed re-authentication during the ceremony cancels, hides the progress and abandons the refresh`() =
        runTest {
            val registrarWorking = CompletableDeferred<Unit>()
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    registrarWorking.await()
                    Registered(RESPONSE_JSON)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(AuthenticationDismissed)
                assertThat(awaitItem()).isEqualTo(Cancel)
                registrarWorking.complete(Unit)
                advanceUntilIdle()
                expectNoEvents()
            }
            assertThat(viewModel.viewState.value.showProgress).isFalse()
            verify(get<SessionRefreshTrackingFlow>()).notifySessionRefreshAbandoned()
        }

    @Test
    fun `a closed MFA dialog during a creation fails with the save failure and abandons the refresh`() =
        runTest {
            val registrarWorking = CompletableDeferred<Unit>()
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    registrarWorking.await()
                    Registered(RESPONSE_JSON)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(MfaClosed)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSKEY_SAVE_FAILED))
                registrarWorking.complete(Unit)
                advanceUntilIdle()
                expectNoEvents()
            }
            assertThat(viewModel.viewState.value.showProgress).isFalse()
            verify(get<SessionRefreshTrackingFlow>()).notifySessionRefreshAbandoned()
        }

    @Test
    fun `a closed MFA dialog during an assertion fails with the fetch failure`() =
        runTest {
            val signerWorking = CompletableDeferred<Unit>()
            get<PasskeyAssertionSigner>().stub {
                onBlocking { sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY) } doSuspendableAnswer {
                    signerWorking.await()
                    Signed(RESPONSE_JSON)
                }
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(MfaClosed)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(SECRET_FETCH_FAILURE))
                signerWorking.complete(Unit)
                advanceUntilIdle()
                expectNoEvents()
            }
        }

    @Test
    fun `a closed MFA dialog before the ceremony is ignored`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(MfaClosed)
                advanceUntilIdle()
                expectNoEvents()
            }
            verify(get<SessionRefreshTrackingFlow>(), never()).notifySessionRefreshAbandoned()
        }

    @Test
    fun `a dismissed authentication after the ceremony ended is ignored`() =
        runTest {
            get<PasskeyRegistrationInteractor>().stub {
                onBlocking { register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) } doReturn Registered(RESPONSE_JSON)
            }
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
                viewModel.onIntent(AuthenticationDismissed)
                advanceUntilIdle()
                expectNoEvents()
            }
            verify(get<SessionRefreshTrackingFlow>(), never()).notifySessionRefreshAbandoned()
        }
}
