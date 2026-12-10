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

package com.passbolt.mobile.android.feature.authentication.auth.usecase

import com.passbolt.mobile.android.common.BiometricInformationProvider
import com.passbolt.mobile.android.common.usecase.UserIdInput
import com.passbolt.mobile.android.domain.auth.usecase.CheckIfPassphraseFileExistsUseCase
import com.passbolt.mobile.android.domain.auth.usecase.RemoveAllAccountsPassphrasesUseCase
import com.passbolt.mobile.android.domain.biometrickey.BiometricKeyRepository
import org.junit.Test
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.verify
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class BiometryInteractorTest {
    private val checkIfPassphraseFileExistsUseCase = mock<CheckIfPassphraseFileExistsUseCase>()
    private val removeAllAccountsPassphrasesUseCase = mock<RemoveAllAccountsPassphrasesUseCase>()
    private val biometricKeyRepository = mock<BiometricKeyRepository>()
    private val biometricInfoProvider = mock<BiometricInformationProvider>()
    private val systemPromptCipherHolder = mock<SystemPromptCipherHolder>()

    private val biometryInteractor =
        BiometryInteractor(
            checkIfPassphraseFileExistsUseCase = checkIfPassphraseFileExistsUseCase,
            removeAllAccountsPassphrasesUseCase = removeAllAccountsPassphrasesUseCase,
            biometricKeyRepository = biometricKeyRepository,
            biometricInfoProvider = biometricInfoProvider,
            systemPromptCipherHolder = systemPromptCipherHolder,
        )

    @Test
    fun `disabling biometry discards the held system prompt cipher and removes the passphrase files and the key`() {
        biometryInteractor.disableBiometry()

        verify(systemPromptCipherHolder).discard()
        verify(removeAllAccountsPassphrasesUseCase).execute(Unit)
        verify(biometricKeyRepository).removeBiometricKey()
    }

    @Test
    fun `biometric unlock without enrolled biometrics is disabled and the held system prompt cipher is discarded`() {
        whenever(checkIfPassphraseFileExistsUseCase.execute(UserIdInput(USER_ID))) doReturn
            CheckIfPassphraseFileExistsUseCase.Output(passphraseFileExists = true)
        whenever(biometricInfoProvider.hasBiometricSetUp()) doReturn false

        biometryInteractor.onBiometryReady(USER_ID) {}

        verify(systemPromptCipherHolder).discard()
        verify(biometricKeyRepository).removeBiometricKey()
    }

    @Test
    fun `ready biometry keeps the held system prompt cipher`() {
        whenever(checkIfPassphraseFileExistsUseCase.execute(UserIdInput(USER_ID))) doReturn
            CheckIfPassphraseFileExistsUseCase.Output(passphraseFileExists = true)
        whenever(biometricInfoProvider.hasBiometricSetUp()) doReturn true

        biometryInteractor.onBiometryReady(USER_ID) {}

        verifyNoInteractions(systemPromptCipherHolder, biometricKeyRepository)
    }

    private companion object {
        private const val USER_ID = "user-id"
    }
}
