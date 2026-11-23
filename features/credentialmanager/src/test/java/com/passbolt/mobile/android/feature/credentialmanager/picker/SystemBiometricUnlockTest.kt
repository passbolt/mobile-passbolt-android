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

import androidx.biometric.BiometricPrompt.ERROR_USER_CANCELED
import androidx.credentials.provider.AuthenticationError
import androidx.credentials.provider.BiometricPromptResult
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.commontest.TestCoroutineLaunchContext
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.core.passphrasememorycache.PotentialPassphrase.Passphrase
import com.passbolt.mobile.android.core.passphrasememorycache.PotentialPassphrase.PassphraseNotPresent
import com.passbolt.mobile.android.domain.auth.usecase.GetPassphraseUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SystemPromptCipherHolder
import kotlinx.coroutines.ExperimentalCoroutinesApi
import org.junit.Test
import org.mockito.kotlin.any
import org.mockito.kotlin.doAnswer
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.doThrow
import org.mockito.kotlin.mock
import org.mockito.kotlin.never
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever
import javax.crypto.Cipher

@OptIn(ExperimentalCoroutinesApi::class)
class SystemBiometricUnlockTest {
    private val systemPromptCipherHolder = SystemPromptCipherHolder(TestCoroutineLaunchContext())
    private val getPassphraseUseCase = mock<GetPassphraseUseCase>()
    private val passphraseMemoryCache = mock<PassphraseMemoryCache>()
    private val cipher = mock<Cipher>()

    private val systemBiometricUnlock =
        SystemBiometricUnlock(
            systemPromptCipherHolder = systemPromptCipherHolder,
            getPassphraseUseCase = getPassphraseUseCase,
            passphraseMemoryCache = passphraseMemoryCache,
        )

    @Test
    fun `a successful prompt decrypts the passphrase with the held cipher, caches it and wipes the copy`() {
        holdCipher()
        val decrypted = PASSPHRASE.toByteArray()
        whenever(getPassphraseUseCase.execute(GetPassphraseUseCase.Input(USER_ID, cipher))) doReturn
            GetPassphraseUseCase.Output(Passphrase(decrypted))
        val cached = captureCachedPassphrase()

        assertThat(systemBiometricUnlock.unlock(USER_ID, successfulResult())).isTrue()

        assertThat(cached.value).isEqualTo(PASSPHRASE.toByteArray())
        assertThat(decrypted).isEqualTo(ByteArray(decrypted.size))
        verify(passphraseMemoryCache, never()).get()
        verify(cipher, never()).doFinal()
        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    @Test
    fun `no prompt result verifies on screen and invalidates the held cipher`() {
        holdCipher()

        assertThat(systemBiometricUnlock.unlock(USER_ID, biometricPromptResult = null)).isFalse()

        verifyNoInteractions(getPassphraseUseCase, passphraseMemoryCache)
        verify(cipher).doFinal()
        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    @Test
    fun `a failed prompt verifies on screen without decrypting and invalidates the held cipher`() {
        holdCipher()

        assertThat(systemBiometricUnlock.unlock(USER_ID, failedResult())).isFalse()

        verifyNoInteractions(getPassphraseUseCase, passphraseMemoryCache)
        verify(cipher).doFinal()
        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    @Test
    fun `a successful prompt without a held cipher renews a still cached passphrase and wipes the copy`() {
        val cachedCopy = PASSPHRASE.toByteArray()
        whenever(passphraseMemoryCache.get()) doReturn Passphrase(cachedCopy)
        val cached = captureCachedPassphrase()

        assertThat(systemBiometricUnlock.unlock(USER_ID, successfulResult())).isTrue()

        assertThat(cached.value).isEqualTo(PASSPHRASE.toByteArray())
        assertThat(cachedCopy).isEqualTo(ByteArray(cachedCopy.size))
        verifyNoInteractions(getPassphraseUseCase)
    }

    @Test
    fun `a successful prompt without a held cipher and without a cached passphrase verifies on screen`() {
        whenever(passphraseMemoryCache.get()) doReturn PassphraseNotPresent()

        assertThat(systemBiometricUnlock.unlock(USER_ID, successfulResult())).isFalse()

        verify(passphraseMemoryCache, never()).set(any())
        verifyNoInteractions(getPassphraseUseCase)
    }

    @Test
    fun `a cipher held for another account is invalidated and the cached passphrase is renewed`() {
        systemPromptCipherHolder.cipherFor(ANOTHER_USER_ID) { cipher }
        whenever(passphraseMemoryCache.get()) doReturn Passphrase(PASSPHRASE.toByteArray())
        val cached = captureCachedPassphrase()

        assertThat(systemBiometricUnlock.unlock(USER_ID, successfulResult())).isTrue()

        assertThat(cached.value).isEqualTo(PASSPHRASE.toByteArray())
        verifyNoInteractions(getPassphraseUseCase)
        verify(cipher).doFinal()
        assertThat(systemPromptCipherHolder.take(ANOTHER_USER_ID)).isNull()
    }

    @Test
    fun `a passphrase that cannot be decrypted invalidates the cipher and falls back to a still cached passphrase`() {
        holdCipher()
        whenever(getPassphraseUseCase.execute(GetPassphraseUseCase.Input(USER_ID, cipher))) doThrow
            IllegalStateException("Key user not authenticated")
        whenever(passphraseMemoryCache.get()) doReturn Passphrase(PASSPHRASE.toByteArray())
        val cached = captureCachedPassphrase()

        assertThat(systemBiometricUnlock.unlock(USER_ID, successfulResult())).isTrue()

        assertThat(cached.value).isEqualTo(PASSPHRASE.toByteArray())
        verify(cipher).doFinal()
    }

    @Test
    fun `a passphrase that cannot be decrypted without a cached passphrase verifies on screen`() {
        holdCipher()
        whenever(getPassphraseUseCase.execute(GetPassphraseUseCase.Input(USER_ID, cipher))) doThrow
            IllegalStateException("Key user not authenticated")
        whenever(passphraseMemoryCache.get()) doReturn PassphraseNotPresent()

        assertThat(systemBiometricUnlock.unlock(USER_ID, successfulResult())).isFalse()

        verify(passphraseMemoryCache, never()).set(any())
    }

    @Test
    fun `an empty passphrase file invalidates the cipher the prompt authorised and verifies on screen`() {
        holdCipher()
        whenever(getPassphraseUseCase.execute(GetPassphraseUseCase.Input(USER_ID, cipher))) doReturn
            GetPassphraseUseCase.Output(PassphraseNotPresent())
        whenever(passphraseMemoryCache.get()) doReturn PassphraseNotPresent()

        assertThat(systemBiometricUnlock.unlock(USER_ID, successfulResult())).isFalse()

        verify(passphraseMemoryCache, never()).set(any())
        verify(cipher).doFinal()
    }

    @Test
    fun `discarding the unused cipher invalidates the held cipher without touching the passphrase`() {
        holdCipher()

        systemBiometricUnlock.discardUnusedCipher()

        verify(cipher).doFinal()
        verifyNoInteractions(getPassphraseUseCase, passphraseMemoryCache)
        assertThat(systemPromptCipherHolder.take(USER_ID)).isNull()
    }

    private fun holdCipher() {
        systemPromptCipherHolder.cipherFor(USER_ID) { cipher }
    }

    private fun captureCachedPassphrase(): CachedPassphrase {
        val cached = CachedPassphrase()
        doAnswer { invocation ->
            cached.value = invocation.getArgument<ByteArray>(0).copyOf()
            null
        }.whenever(passphraseMemoryCache).set(any())
        return cached
    }

    private fun successfulResult() =
        mock<BiometricPromptResult> {
            on { isSuccessful } doReturn true
        }

    private fun failedResult(): BiometricPromptResult {
        val userCanceled = mock<AuthenticationError> { on { errorCode } doReturn ERROR_USER_CANCELED }
        return mock {
            on { isSuccessful } doReturn false
            on { authenticationError } doReturn userCanceled
        }
    }

    private class CachedPassphrase {
        var value: ByteArray? = null
    }

    private companion object {
        private const val USER_ID = "user-id"
        private const val ANOTHER_USER_ID = "another-user-id"
        private const val PASSPHRASE = "passphrase"
    }
}
