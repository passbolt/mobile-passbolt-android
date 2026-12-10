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

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.SignIn
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionResolver
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.Initialize
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.NavigateToAuth
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEYS_DISABLED_BY_ADMINISTRATOR
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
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
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class CredentialManagerViewModelPasskeySwitchTest : KoinTest {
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
    fun `a passkey creation with passkeys turned off by the administrator fails before the vault is unlocked`() =
        runTest {
            turnPasskeysOff()
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSKEYS_DISABLED_BY_ADMINISTRATOR))
            }
            verify(get<SystemBiometricUnlock>()).discardUnusedCipher()
            verify(get<SystemBiometricUnlock>(), never()).unlock(any(), anyOrNull())
            verifyNoInteractions(get<PassphraseMemoryCache>(), get<BackendSessionResolver>(), get<PasskeyRegistrationInteractor>())
        }

    @Test
    fun `a passkey entry with passkeys turned off by the administrator fails before the vault is unlocked`() =
        runTest {
            turnPasskeysOff()
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSKEYS_DISABLED_BY_ADMINISTRATOR))
            }
            verify(get<SystemBiometricUnlock>()).discardUnusedCipher()
            verify(get<SystemBiometricUnlock>(), never()).unlock(any(), anyOrNull())
            verifyNoInteractions(get<PassphraseMemoryCache>(), get<BackendSessionResolver>(), get<PasskeyAssertionSigner>())
        }

    @Test
    fun `a password entry goes on to the verification with passkeys turned off by the administrator`() =
        runTest {
            turnPasskeysOff()
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordEntry()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
            }
            verifyNoInteractions(get<IsPasskeyProviderEnabledUseCase>())
        }

    @Test
    fun `a password save goes on to the verification with passkeys turned off by the administrator`() =
        runTest {
            turnPasskeysOff()
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(Initialize)
                assertThat(awaitItem()).isEqualTo(NavigateToAuth(SignIn))
            }
            verifyNoInteractions(get<IsPasskeyProviderEnabledUseCase>())
        }

    private fun turnPasskeysOff() {
        whenever { get<IsPasskeyProviderEnabledUseCase>().execute(Unit) }
            .thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = false))
    }
}
