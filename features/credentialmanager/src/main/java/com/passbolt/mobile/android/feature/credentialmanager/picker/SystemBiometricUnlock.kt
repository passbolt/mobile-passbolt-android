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
import com.passbolt.mobile.android.common.extension.erase
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.core.passphrasememorycache.PotentialPassphrase
import com.passbolt.mobile.android.core.passphrasememorycache.PotentialPassphrase.Passphrase
import com.passbolt.mobile.android.core.passphrasememorycache.PotentialPassphrase.PassphraseNotPresent
import com.passbolt.mobile.android.core.passphrasememorycache.usePassphraseCopy
import com.passbolt.mobile.android.domain.auth.usecase.GetPassphraseUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SystemPromptCipherHolder
import timber.log.Timber
import javax.crypto.Cipher

internal class SystemBiometricUnlock(
    private val systemPromptCipherHolder: SystemPromptCipherHolder,
    private val getPassphraseUseCase: GetPassphraseUseCase,
    private val passphraseMemoryCache: PassphraseMemoryCache,
) {
    fun unlock(
        userId: String,
        biometricPromptResult: BiometricPromptResult?,
    ): Boolean =
        when {
            biometricPromptResult == null -> {
                Timber.d("[CredMan] The sheet ran no biometric prompt, verifying on screen")
                discardUnusedCipher()
                false
            }
            !biometricPromptResult.isSuccessful -> {
                Timber.w(
                    "[CredMan] The system biometric prompt failed with error code %d, verifying on screen",
                    biometricPromptResult.authenticationError?.errorCode,
                )
                discardUnusedCipher()
                false
            }
            else -> unlockVerifiedUser(userId, systemPromptCipherHolder.take(userId))
        }

    fun discardUnusedCipher() {
        systemPromptCipherHolder.discard()
    }

    private fun unlockVerifiedUser(
        userId: String,
        cipher: Cipher?,
    ): Boolean {
        if (cipher == null) {
            Timber.w("[CredMan] The system biometric prompt succeeded but its cipher is no longer held")
        } else if (cachePassphrase(userId, cipher)) {
            return true
        }
        if (renewCachedPassphrase()) {
            return true
        }
        Timber.w("[CredMan] The system biometric prompt verified the user but no passphrase is available, verifying on screen")
        return false
    }

    private fun cachePassphrase(
        userId: String,
        cipher: Cipher,
    ): Boolean {
        val isPassphraseCached =
            when (val potentialPassphrase = decryptPassphrase(userId, cipher)) {
                is Passphrase -> {
                    try {
                        passphraseMemoryCache.set(potentialPassphrase.passphrase)
                    } finally {
                        potentialPassphrase.passphrase.erase()
                    }
                    Timber.d("[CredMan] The system biometric prompt verified the user, passphrase decrypted and cached")
                    true
                }
                is PassphraseNotPresent -> {
                    Timber.w("[CredMan] The passphrase file is empty")
                    false
                }
                null -> false
            }
        if (!isPassphraseCached) {
            systemPromptCipherHolder.invalidate(cipher)
        }
        return isPassphraseCached
    }

    private fun decryptPassphrase(
        userId: String,
        cipher: Cipher,
    ): PotentialPassphrase? =
        try {
            getPassphraseUseCase.execute(GetPassphraseUseCase.Input(userId, cipher)).potentialPassphrase
        } catch (exception: Exception) {
            Timber.w(exception, "[CredMan] The passphrase could not be decrypted with the system prompt cipher")
            null
        }

    private fun renewCachedPassphrase(): Boolean =
        passphraseMemoryCache.usePassphraseCopy(
            onPassphraseNotPresent = { false },
        ) { passphrase ->
            passphraseMemoryCache.set(passphrase)
            Timber.d("[CredMan] The system biometric prompt verified the user, the cached passphrase is renewed")
            true
        }
}
