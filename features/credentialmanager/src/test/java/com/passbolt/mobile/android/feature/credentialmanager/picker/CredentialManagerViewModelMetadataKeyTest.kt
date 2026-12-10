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
import com.passbolt.mobile.android.core.architecture.result.DomainResult
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.domain.metadata.interactor.MetadataPrivateKeysHelperInteractor
import com.passbolt.mobile.android.domain.metadata.interactor.MetadataPrivateKeysHelperInteractor.Output.KeyUploadFailure
import com.passbolt.mobile.android.domain.metadata.interactor.MetadataPrivateKeysHelperInteractor.Output.Success
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.DismissMetadataKeyDialog
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.TrustNewMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.TrustedMetadataKeyDeleted
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.UserAuthenticated
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordSavedResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PublicKeyResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.Cancel
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.DeletedMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.MetadataKeyToTrust
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveDeletedMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveMetadataKeyToTrust
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.Saved
import com.passbolt.mobile.android.ui.NewMetadataKeyToTrustModel
import com.passbolt.mobile.android.ui.TrustedKeyDeletedModel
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
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.stub
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

@OptIn(ExperimentalCoroutinesApi::class)
class CredentialManagerViewModelMetadataKeyTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testModule)
        }

    private val testDispatcher = StandardTestDispatcher()
    private val keyToTrust = mock<NewMetadataKeyToTrustModel>()
    private val deletedKey = TrustedKeyDeletedModel(keyFingerprint = "fingerprint", signedUsername = "ada@passbolt.com", signedName = "Ada")

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        getKoin().setupDefaultMocks()
        get<PassphraseMemoryCache>().stub {
            on { getSessionDurationSeconds() } doReturn 300L
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `a changed metadata key during a passkey save shows the trust dialog and returns nothing`() =
        runTest {
            registrarAnswers(MetadataKeyToTrust(keyToTrust))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                expectNoEvents()
            }

            assertThat(viewModel.viewState.value.metadataKeyModifiedDialog).isSameInstanceAs(keyToTrust)
            assertThat(viewModel.viewState.value.metadataKeyDeletedDialog).isNull()
            assertThat(viewModel.viewState.value.showProgress).isFalse()
        }

    @Test
    fun `a deleted trusted metadata key during a passkey save shows the deleted key dialog and returns nothing`() =
        runTest {
            registrarAnswers(DeletedMetadataKey(deletedKey))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                expectNoEvents()
            }

            assertThat(viewModel.viewState.value.metadataKeyDeletedDialog).isEqualTo(deletedKey)
            assertThat(viewModel.viewState.value.metadataKeyModifiedDialog).isNull()
            assertThat(viewModel.viewState.value.showProgress).isFalse()
        }

    @Test
    fun `trusting the new metadata key saves the passkey again and returns the response`() =
        runTest {
            registrarAnswers(MetadataKeyToTrust(keyToTrust), Registered(RESPONSE_JSON))
            trustAnswers(Success)
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(TrustNewMetadataKey(keyToTrust))
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
            }

            assertThat(viewModel.viewState.value.metadataKeyModifiedDialog).isNull()
            assertThat(viewModel.viewState.value.showProgress).isFalse()
            verify(get<MetadataPrivateKeysHelperInteractor>()).trustNewKey(keyToTrust)
            verify(get<PasskeyRegistrationInteractor>(), times(2)).register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `confirming the deleted metadata key saves the passkey again and returns the response`() =
        runTest {
            registrarAnswers(DeletedMetadataKey(deletedKey), Registered(RESPONSE_JSON))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(TrustedMetadataKeyDeleted)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PublicKeyResponse(RESPONSE_JSON)))
            }

            assertThat(viewModel.viewState.value.metadataKeyDeletedDialog).isNull()
            verify(get<MetadataPrivateKeysHelperInteractor>()).deletedTrustedMetadataPrivateKey()
            verify(get<PasskeyRegistrationInteractor>(), times(2)).register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `dismissing the metadata key dialog cancels the request and nothing is trusted or saved again`() =
        runTest {
            listOf(MetadataKeyToTrust(keyToTrust), DeletedMetadataKey(deletedKey)).forEach { registration ->
                registrarAnswers(registration)
                val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

                viewModel.sideEffect.test {
                    viewModel.onIntent(UserAuthenticated)
                    viewModel.onIntent(DismissMetadataKeyDialog)
                    assertThat(awaitItem()).isEqualTo(Cancel)
                }

                assertThat(viewModel.viewState.value.metadataKeyModifiedDialog).isNull()
                assertThat(viewModel.viewState.value.metadataKeyDeletedDialog).isNull()
            }
            verifyNoInteractions(get<MetadataPrivateKeysHelperInteractor>())
            verify(get<PasskeyRegistrationInteractor>(), times(2)).register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `a new metadata key that cannot be trusted fails the passkey save and nothing is saved again`() =
        runTest {
            registrarAnswers(MetadataKeyToTrust(keyToTrust))
            trustAnswers(KeyUploadFailure(DomainResult.Incomplete.NotCached))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(TrustNewMetadataKey(keyToTrust))
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSKEY_SAVE_FAILED))
            }

            assertThat(viewModel.viewState.value.showProgress).isFalse()
            verify(get<PasskeyRegistrationInteractor>()).register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `trusting a new metadata key that throws fails the passkey save`() =
        runTest {
            registrarAnswers(MetadataKeyToTrust(keyToTrust))
            val helper = get<MetadataPrivateKeysHelperInteractor>()
            whenever { helper.trustNewKey(keyToTrust) }.thenThrow(IllegalStateException("unexpected"))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(TrustNewMetadataKey(keyToTrust))
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSKEY_SAVE_FAILED))
            }
        }

    @Test
    fun `a metadata key that has to be reviewed a second time fails the passkey save without a second dialog`() =
        runTest {
            registrarAnswers(MetadataKeyToTrust(keyToTrust), DeletedMetadataKey(deletedKey))
            trustAnswers(Success)
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(TrustNewMetadataKey(keyToTrust))
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSKEY_SAVE_FAILED))
            }

            assertThat(viewModel.viewState.value.metadataKeyModifiedDialog).isNull()
            assertThat(viewModel.viewState.value.metadataKeyDeletedDialog).isNull()
            verify(get<PasskeyRegistrationInteractor>(), times(2)).register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `a trust answer with no metadata key dialog shown is ignored`() =
        runTest {
            val viewModel: CredentialManagerViewModel = get { parametersOf(passkeyCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(TrustNewMetadataKey(keyToTrust))
                viewModel.onIntent(TrustedMetadataKeyDeleted)
                expectNoEvents()
            }

            verifyNoInteractions(get<MetadataPrivateKeysHelperInteractor>())
            verify(get<PasskeyRegistrationInteractor>(), never()).register(any(), any())
        }

    @Test
    fun `a changed metadata key during a password save shows the trust dialog and returns nothing`() =
        runTest {
            passwordSaverAnswers(SaveMetadataKeyToTrust(keyToTrust))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                expectNoEvents()
            }

            assertThat(viewModel.viewState.value.metadataKeyModifiedDialog).isSameInstanceAs(keyToTrust)
            assertThat(viewModel.viewState.value.showProgress).isFalse()
        }

    @Test
    fun `a deleted trusted metadata key during a password save shows the deleted key dialog and returns nothing`() =
        runTest {
            passwordSaverAnswers(SaveDeletedMetadataKey(deletedKey))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                expectNoEvents()
            }

            assertThat(viewModel.viewState.value.metadataKeyDeletedDialog).isEqualTo(deletedKey)
            assertThat(viewModel.viewState.value.showProgress).isFalse()
        }

    @Test
    fun `trusting the new metadata key saves the password again and confirms the save`() =
        runTest {
            passwordSaverAnswers(SaveMetadataKeyToTrust(keyToTrust), Saved)
            trustAnswers(Success)
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(TrustNewMetadataKey(keyToTrust))
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PasswordSavedResponse))
            }

            assertThat(viewModel.viewState.value.metadataKeyModifiedDialog).isNull()
            verify(get<MetadataPrivateKeysHelperInteractor>()).trustNewKey(keyToTrust)
            verify(get<PasswordSaveInteractor>(), times(2)).save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `confirming the deleted metadata key saves the password again and confirms the save`() =
        runTest {
            passwordSaverAnswers(SaveDeletedMetadataKey(deletedKey), Saved)
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(TrustedMetadataKeyDeleted)
                assertThat(awaitItem()).isEqualTo(ReturnResponse(PasswordSavedResponse))
            }

            verify(get<MetadataPrivateKeysHelperInteractor>()).deletedTrustedMetadataPrivateKey()
            verify(get<PasswordSaveInteractor>(), times(2)).save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `dismissing the metadata key dialog cancels the password save and nothing is trusted or saved again`() =
        runTest {
            passwordSaverAnswers(SaveMetadataKeyToTrust(keyToTrust))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(DismissMetadataKeyDialog)
                assertThat(awaitItem()).isEqualTo(Cancel)
            }

            assertThat(viewModel.viewState.value.metadataKeyModifiedDialog).isNull()
            verifyNoInteractions(get<MetadataPrivateKeysHelperInteractor>())
            verify(get<PasswordSaveInteractor>()).save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `a new metadata key that cannot be trusted fails the password save and nothing is saved again`() =
        runTest {
            passwordSaverAnswers(SaveMetadataKeyToTrust(keyToTrust))
            trustAnswers(KeyUploadFailure(DomainResult.Incomplete.NotCached))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(TrustNewMetadataKey(keyToTrust))
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSWORD_SAVE_FAILED))
            }

            verify(get<PasswordSaveInteractor>()).save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY)
        }

    @Test
    fun `a metadata key that has to be reviewed a second time fails the password save without a second dialog`() =
        runTest {
            passwordSaverAnswers(SaveDeletedMetadataKey(deletedKey), SaveMetadataKeyToTrust(keyToTrust))
            val viewModel: CredentialManagerViewModel = get { parametersOf(passwordCreation()) }

            viewModel.sideEffect.test {
                viewModel.onIntent(UserAuthenticated)
                viewModel.onIntent(TrustedMetadataKeyDeleted)
                assertThat(awaitItem()).isEqualTo(ReturnFailure(PASSWORD_SAVE_FAILED))
            }

            assertThat(viewModel.viewState.value.metadataKeyModifiedDialog).isNull()
            assertThat(viewModel.viewState.value.metadataKeyDeletedDialog).isNull()
            verify(get<PasswordSaveInteractor>(), times(2)).save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY)
        }

    private fun registrarAnswers(
        first: PasskeyRegistrationResult,
        vararg next: PasskeyRegistrationResult,
    ) {
        val registrar = get<PasskeyRegistrationInteractor>()
        whenever { registrar.register(REQUEST_JSON, DEFAULT_CALLER_IDENTITY) }.thenReturn(first, *next)
    }

    private fun passwordSaverAnswers(
        first: PasswordSaveResult,
        vararg next: PasswordSaveResult,
    ) {
        val saver = get<PasswordSaveInteractor>()
        whenever { saver.save(PASSWORD_USER_NAME, USER_PASSWORD, DEFAULT_CALLER_IDENTITY) }.thenReturn(first, *next)
    }

    private fun trustAnswers(output: MetadataPrivateKeysHelperInteractor.Output) {
        val helper = get<MetadataPrivateKeysHelperInteractor>()
        whenever { helper.trustNewKey(keyToTrust) }.thenReturn(output)
    }
}
