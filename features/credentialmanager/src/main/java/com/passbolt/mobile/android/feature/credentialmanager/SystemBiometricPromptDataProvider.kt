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
import androidx.biometric.BiometricPrompt
import androidx.credentials.provider.BiometricPromptData
import com.passbolt.mobile.android.common.BiometricInformationProvider
import com.passbolt.mobile.android.common.usecase.UserIdInput
import com.passbolt.mobile.android.core.envinfo.EnvInfoProvider
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.auth.usecase.CheckIfPassphraseFileExistsUseCase
import com.passbolt.mobile.android.encryptedstorage.biometric.BiometricCipher
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SystemPromptCipherHolder
import timber.log.Timber
import javax.crypto.Cipher

internal class SystemBiometricPromptDataProvider(
    private val envInfoProvider: EnvInfoProvider,
    private val getSelectedAccountUseCase: GetSelectedAccountUseCase,
    private val checkIfPassphraseFileExistsUseCase: CheckIfPassphraseFileExistsUseCase,
    private val biometricInformationProvider: BiometricInformationProvider,
    private val biometricCipher: BiometricCipher,
    private val systemPromptCipherHolder: SystemPromptCipherHolder,
) {
    fun provide(): BiometricPromptData? =
        if (envInfoProvider.provideEnvInfo().sdkInt < Build.VERSION_CODES.VANILLA_ICE_CREAM) {
            unavailable("Android below 15")
        } else {
            promptDataForSelectedAccount()
        }

    private fun promptDataForSelectedAccount(): BiometricPromptData? {
        val userId = getSelectedAccountUseCase.execute(Unit).selectedAccount
        return when {
            userId == null -> unavailable("no selected account")
            !checkIfPassphraseFileExistsUseCase.execute(UserIdInput(userId)).passphraseFileExists ->
                unavailable("biometric unlock is not set up")
            !biometricInformationProvider.hasBiometricSetUp() -> unavailable("no biometrics enrolled")
            else -> systemPromptCipherHolder.cipherFor(userId) { biometricDecryptCipher(userId) }?.let(::promptData)
        }
    }

    private fun biometricDecryptCipher(userId: String): Cipher? =
        try {
            biometricCipher.getBiometricDecryptCipher(userId)
        } catch (exception: KeyPermanentlyInvalidatedException) {
            Timber.w(exception, "[CredMan] No system biometric prompt: the biometric key is invalidated")
            null
        } catch (exception: Exception) {
            Timber.e(exception, "[CredMan] No system biometric prompt: the biometric cipher is unavailable")
            null
        }

    private fun promptData(cipher: Cipher): BiometricPromptData {
        Timber.d("[CredMan] System biometric prompt attached to the sheet")
        return BiometricPromptData
            .Builder()
            .setAllowedAuthenticators(BIOMETRIC_STRONG)
            .setCryptoObject(BiometricPrompt.CryptoObject(cipher))
            .build()
    }

    private fun unavailable(reason: String): BiometricPromptData? {
        Timber.d("[CredMan] No system biometric prompt: %s", reason)
        return null
    }
}
