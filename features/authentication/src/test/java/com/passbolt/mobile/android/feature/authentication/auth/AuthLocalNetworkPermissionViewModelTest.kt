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

package com.passbolt.mobile.android.feature.authentication.auth

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig
import com.passbolt.mobile.android.core.navigation.AppContext
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.GrantLocalNetworkPermission
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.LocalNetworkPermissionResolved
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.PassphraseInputChanged
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.SignIn
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.SkipLocalNetworkPermission
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.HideKeyboard
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.NavigateToAppSettings
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.RequestLocalNetworkPermission
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.ShowErrorSnackbar
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.CONNECTION_FAILURE
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetAndVerifyServerKeysAndTimeInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.LocalNetworkPermissionInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.ServerKeysWarmup
import com.passbolt.mobile.android.feature.authentication.auth.usecase.VerifyPassphraseUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.test.StandardTestDispatcher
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
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import kotlin.test.assertIs

@OptIn(ExperimentalCoroutinesApi::class)
class AuthLocalNetworkPermissionViewModelTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testAuthModule)
        }

    private val testDispatcher = StandardTestDispatcher()

    private lateinit var viewModel: AuthViewModel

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
    fun `local network permission dialog is shown and server contact deferred when the server is local`() =
        runTest {
            stubLocalNetworkPermissionAsked()
            val warmup: ServerKeysWarmup = get()

            viewModel = get(parameters = { parametersOf(AuthConfig.Startup, USER_ID, AppContext.APP) })

            viewModel.viewState.filter { it.showLocalNetworkPermissionDialog }.test {
                awaitItem()
            }
            verify(warmup, never()).warmUp(any())
        }

    @Test
    fun `granting from the local network permission dialog requests the permission`() =
        runTest {
            stubLocalNetworkPermissionAsked()

            viewModel = get(parameters = { parametersOf(AuthConfig.Startup, USER_ID, AppContext.APP) })
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.sideEffect.test {
                viewModel.onIntent(GrantLocalNetworkPermission)
                assertIs<RequestLocalNetworkPermission>(awaitItem())
            }
            assertThat(viewModel.viewState.value.showLocalNetworkPermissionDialog).isFalse()
        }

    @Test
    fun `authentication starts once the local network permission is resolved`() =
        runTest {
            stubLocalNetworkPermissionAsked()
            val warmup: ServerKeysWarmup = get()
            val localNetworkPermissionInteractor: LocalNetworkPermissionInteractor = get()

            viewModel = get(parameters = { parametersOf(AuthConfig.Startup, USER_ID, AppContext.APP) })
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onIntent(GrantLocalNetworkPermission)
            viewModel.onIntent(LocalNetworkPermissionResolved(granted = false, canAskAgain = true))

            verify(localNetworkPermissionInteractor).permissionResolved(granted = false)
            verify(warmup).warmUp(USER_ID)
        }

    @Test
    fun `not now skips the local network permission and starts authentication`() =
        runTest {
            stubLocalNetworkPermissionAsked()
            val warmup: ServerKeysWarmup = get()
            val localNetworkPermissionInteractor: LocalNetworkPermissionInteractor = get()

            viewModel = get(parameters = { parametersOf(AuthConfig.Startup, USER_ID, AppContext.APP) })
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onIntent(SkipLocalNetworkPermission)

            assertThat(viewModel.viewState.value.showLocalNetworkPermissionDialog).isFalse()
            verify(localNetworkPermissionInteractor).permissionSkipped()
            verify(warmup).warmUp(USER_ID)
        }

    @Test
    fun `local network permission dialog is not shown when the interactor does not ask`() =
        runTest {
            stubLocalNetworkPermissionMissingButNotAsked()
            val warmup: ServerKeysWarmup = get()

            viewModel = get(parameters = { parametersOf(AuthConfig.Startup, USER_ID, AppContext.APP) })
            testDispatcher.scheduler.advanceUntilIdle()

            assertThat(viewModel.viewState.value.showLocalNetworkPermissionDialog).isFalse()
            verify(warmup).warmUp(USER_ID)
        }

    @Test
    fun `passphrase-only and MFA configs never ask for the local network permission`() =
        runTest {
            val localNetworkPermissionInteractor: LocalNetworkPermissionInteractor = get()

            listOf(AuthConfig.RefreshPassphrase, AuthConfig.Mfa("totp")).forEach { config ->
                viewModel = get(parameters = { parametersOf(config, USER_ID, AppContext.APP) })
                testDispatcher.scheduler.advanceUntilIdle()
            }

            verify(localNetworkPermissionInteractor, never()).shouldAskForPermission(any())
        }

    @Test
    fun `server not reachable offers granting the local network permission when it is missing`() =
        runTest {
            stubCorrectPassphrase()
            stubServerKeysFailure(GetAndVerifyServerKeysAndTimeInteractor.Error.ServerNotReachable(SERVER_URL))
            stubLocalNetworkPermissionMissingButNotAsked()
            viewModel = get(parameters = { parametersOf(AuthConfig.Startup, USER_ID, AppContext.APP) })
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.viewState.filter { it.showServerNotReachable }.test {
                viewModel.onIntent(PassphraseInputChanged("passphrase".toByteArray()))
                viewModel.onIntent(SignIn)

                val state = awaitItem()
                assertThat(state.serverNotReachableDomain).isEqualTo(SERVER_URL)
                assertThat(state.canGrantLocalNetworkPermission).isTrue()
            }
        }

    @Test
    fun `no network error shows the server not reachable dialog only when the local network permission is missing`() =
        runTest {
            stubCorrectPassphrase()
            stubServerKeysFailure(GetAndVerifyServerKeysAndTimeInteractor.Error.NoNetwork)
            viewModel = get(parameters = { parametersOf(AuthConfig.Startup, USER_ID, AppContext.APP) })
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.sideEffect.test {
                viewModel.onIntent(PassphraseInputChanged("passphrase".toByteArray()))
                viewModel.onIntent(SignIn)
                assertIs<HideKeyboard>(awaitItem())
                val error = awaitItem()
                assertIs<ShowErrorSnackbar>(error)
                assertThat(error.kind).isEqualTo(CONNECTION_FAILURE)
            }

            stubLocalNetworkPermissionMissingButNotAsked()
            viewModel.viewState.filter { it.showServerNotReachable }.test {
                viewModel.onIntent(SignIn)
                assertThat(awaitItem().canGrantLocalNetworkPermission).isTrue()
            }
        }

    @Test
    fun `granting from the server not reachable dialog requests the permission and opens settings when it cannot be asked again`() =
        runTest {
            stubCorrectPassphrase()
            stubServerKeysFailure(GetAndVerifyServerKeysAndTimeInteractor.Error.ServerNotReachable(SERVER_URL))
            stubLocalNetworkPermissionMissingButNotAsked()
            viewModel = get(parameters = { parametersOf(AuthConfig.Startup, USER_ID, AppContext.APP) })
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.sideEffect.test {
                viewModel.onIntent(PassphraseInputChanged("passphrase".toByteArray()))
                viewModel.onIntent(SignIn)
                assertIs<HideKeyboard>(awaitItem())
                testDispatcher.scheduler.advanceUntilIdle()
                assertThat(viewModel.viewState.value.showServerNotReachable).isTrue()

                viewModel.onIntent(GrantLocalNetworkPermission)
                assertIs<RequestLocalNetworkPermission>(awaitItem())
                assertThat(viewModel.viewState.value.showServerNotReachable).isFalse()

                viewModel.onIntent(LocalNetworkPermissionResolved(granted = false, canAskAgain = false))
                assertIs<NavigateToAppSettings>(awaitItem())
            }
        }

    @Test
    fun `granting the local network permission from the server not reachable dialog re-warms the server keys`() =
        runTest {
            stubCorrectPassphrase()
            stubServerKeysFailure(GetAndVerifyServerKeysAndTimeInteractor.Error.ServerNotReachable(SERVER_URL))
            stubLocalNetworkPermissionMissingButNotAsked()
            val warmup: ServerKeysWarmup = get()
            viewModel = get(parameters = { parametersOf(AuthConfig.Startup, USER_ID, AppContext.APP) })
            testDispatcher.scheduler.advanceUntilIdle()
            viewModel.onIntent(PassphraseInputChanged("passphrase".toByteArray()))
            viewModel.onIntent(SignIn)
            testDispatcher.scheduler.advanceUntilIdle()

            viewModel.onIntent(GrantLocalNetworkPermission)
            viewModel.onIntent(LocalNetworkPermissionResolved(granted = true, canAskAgain = false))

            verify(warmup, times(2)).warmUp(USER_ID)
        }

    private fun stubLocalNetworkPermissionAsked() {
        val localNetworkPermissionInteractor: LocalNetworkPermissionInteractor = get()
        localNetworkPermissionInteractor.stub {
            onBlocking { shouldAskForPermission(any()) } doReturn true
            on { isPermissionMissing } doReturn true
        }
    }

    private fun stubLocalNetworkPermissionMissingButNotAsked() {
        val localNetworkPermissionInteractor: LocalNetworkPermissionInteractor = get()
        localNetworkPermissionInteractor.stub {
            onBlocking { shouldAskForPermission(any()) } doReturn false
            on { isPermissionMissing } doReturn true
        }
    }

    private suspend fun stubCorrectPassphrase() {
        val verifyPassphraseUseCase: VerifyPassphraseUseCase = get()
        whenever(verifyPassphraseUseCase.execute(any())) doReturn VerifyPassphraseUseCase.Output(isCorrect = true)
    }

    private fun stubServerKeysFailure(error: GetAndVerifyServerKeysAndTimeInteractor.Error) {
        val getAndVerifyServerKeysInteractor: GetAndVerifyServerKeysAndTimeInteractor = get()
        getAndVerifyServerKeysInteractor.stub {
            onBlocking { getAndVerifyServerKeys(any(), any(), any()) } doAnswer { invocation ->
                invocation.getArgument<(GetAndVerifyServerKeysAndTimeInteractor.Error) -> Unit>(1)(error)
            }
        }
    }

    private companion object {
        const val SERVER_URL = "https://passbolt.local"
    }
}
