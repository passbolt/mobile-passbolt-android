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

package com.passbolt.mobile.android.feature.credentialmanager

import android.os.Build
import android.security.keystore.KeyPermanentlyInvalidatedException
import androidx.biometric.BiometricManager.Authenticators.BIOMETRIC_STRONG
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.common.BiometricInformationProvider
import com.passbolt.mobile.android.common.usecase.UserIdInput
import com.passbolt.mobile.android.commontest.TestCoroutineLaunchContext
import com.passbolt.mobile.android.core.envinfo.EnvInfo
import com.passbolt.mobile.android.core.envinfo.EnvInfoProvider
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.auth.usecase.CheckIfPassphraseFileExistsUseCase
import com.passbolt.mobile.android.encryptedstorage.biometric.BiometricCipher
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SystemPromptCipherHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Before
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.times
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import javax.crypto.Cipher

@OptIn(ExperimentalCoroutinesApi::class)
class SystemBiometricPromptDataProviderTest {
    private val envInfoProvider = mock<EnvInfoProvider>()
    private val getSelectedAccountUseCase = mock<GetSelectedAccountUseCase>()
    private val checkIfPassphraseFileExistsUseCase = mock<CheckIfPassphraseFileExistsUseCase>()
    private val biometricInformationProvider = mock<BiometricInformationProvider>()
    private val biometricCipher = mock<BiometricCipher>()
    private val systemPromptCipherHolder = SystemPromptCipherHolder(TestCoroutineLaunchContext())
    private val cipher: Cipher = Cipher.getInstance("AES")
    private val anotherCipher: Cipher = Cipher.getInstance("AES")

    private val provider =
        SystemBiometricPromptDataProvider(
            envInfoProvider = envInfoProvider,
            getSelectedAccountUseCase = getSelectedAccountUseCase,
            checkIfPassphraseFileExistsUseCase = checkIfPassphraseFileExistsUseCase,
            biometricInformationProvider = biometricInformationProvider,
            biometricCipher = biometricCipher,
            systemPromptCipherHolder = systemPromptCipherHolder,
        )

    @Before
    fun setUp() {
        stubSdkInt(Build.VERSION_CODES.VANILLA_ICE_CREAM)
        whenever(getSelectedAccountUseCase.execute(Unit)) doReturn GetSelectedAccountUseCase.Output(USER_ID)
        whenever(checkIfPassphraseFileExistsUseCase.execute(UserIdInput(USER_ID))) doReturn
            CheckIfPassphraseFileExistsUseCase.Output(passphraseFileExists = true)
        whenever(biometricInformationProvider.hasBiometricSetUp()) doReturn true
        whenever(biometricCipher.getBiometricDecryptCipher(USER_ID)) doReturn cipher
    }

    @Test
    fun `the prompt asks for strong biometrics with the account's decrypt cipher, which waits for the pick`() {
        val promptData = provider.provide()

        assertThat(promptData?.allowedAuthenticators).isEqualTo(BIOMETRIC_STRONG)
        assertThat(promptData?.cryptoObject?.cipher).isSameInstanceAs(cipher)
        assertThat(systemPromptCipherHolder.take(USER_ID)).isSameInstanceAs(cipher)
    }

    @Test
    fun `a later begin phase for the same account attaches the held cipher without a new keystore operation`() {
        val firstPromptData = provider.provide()

        val secondPromptData = provider.provide()

        assertThat(secondPromptData?.cryptoObject?.cipher).isSameInstanceAs(firstPromptData?.cryptoObject?.cipher)
        verify(biometricCipher, times(1)).getBiometricDecryptCipher(USER_ID)
    }

    @Test
    fun `a begin phase after the pick attaches a fresh cipher`() {
        provider.provide()
        systemPromptCipherHolder.take(USER_ID)
        whenever(biometricCipher.getBiometricDecryptCipher(USER_ID)) doReturn anotherCipher

        assertThat(provider.provide()?.cryptoObject?.cipher).isSameInstanceAs(anotherCipher)
        assertThat(systemPromptCipherHolder.take(USER_ID)).isSameInstanceAs(anotherCipher)
    }

    @Test
    fun `a begin phase for a newly selected account attaches that account's cipher`() {
        provider.provide()
        whenever(getSelectedAccountUseCase.execute(Unit)) doReturn GetSelectedAccountUseCase.Output(ANOTHER_USER_ID)
        whenever(checkIfPassphraseFileExistsUseCase.execute(UserIdInput(ANOTHER_USER_ID))) doReturn
            CheckIfPassphraseFileExistsUseCase.Output(passphraseFileExists = true)
        whenever(biometricCipher.getBiometricDecryptCipher(ANOTHER_USER_ID)) doReturn anotherCipher

        assertThat(provider.provide()?.cryptoObject?.cipher).isSameInstanceAs(anotherCipher)
        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    @Test
    fun `Android 14 gets no prompt and neither the account nor the keystore is touched`() {
        stubSdkInt(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)

        assertThat(provider.provide()).isNull()

        verifyNoInteractions(getSelectedAccountUseCase, checkIfPassphraseFileExistsUseCase, biometricCipher)
        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    @Test
    fun `no selected account gets no prompt`() {
        whenever(getSelectedAccountUseCase.execute(Unit)) doReturn GetSelectedAccountUseCase.Output(null)

        assertThat(provider.provide()).isNull()

        verify(biometricCipher, never()).getBiometricDecryptCipher(any())
        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    @Test
    fun `an account without biometric unlock gets no prompt`() {
        whenever(checkIfPassphraseFileExistsUseCase.execute(UserIdInput(USER_ID))) doReturn
            CheckIfPassphraseFileExistsUseCase.Output(passphraseFileExists = false)

        assertThat(provider.provide()).isNull()

        verify(biometricCipher, never()).getBiometricDecryptCipher(any())
        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    @Test
    fun `an account without enrolled biometrics gets no prompt`() {
        whenever(biometricInformationProvider.hasBiometricSetUp()) doReturn false

        assertThat(provider.provide()).isNull()

        verify(biometricCipher, never()).getBiometricDecryptCipher(any())
        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    @Test
    fun `an invalidated biometric key gets no prompt`() {
        whenever(biometricCipher.getBiometricDecryptCipher(USER_ID)) doThrow KeyPermanentlyInvalidatedException("Key invalidated")

        assertThat(provider.provide()).isNull()

        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    @Test
    fun `an unavailable biometric cipher gets no prompt`() {
        whenever(biometricCipher.getBiometricDecryptCipher(USER_ID)) doThrow SecurityException("Unable to decrypt: No keys found")

        assertThat(provider.provide()).isNull()

        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    private fun stubSdkInt(sdkInt: Int) {
        val envInfo = EnvInfo(deviceName = "deviceName", osName = "osName", sdkInt = sdkInt, appName = "appName")
        whenever(envInfoProvider.provideEnvInfo()) doReturn envInfo
    }

    private companion object {
        private const val USER_ID = "user-id"
        private const val ANOTHER_USER_ID = "another-user-id"
    }
}
