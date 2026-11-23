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

import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import timber.log.Timber
import javax.crypto.Cipher

class SystemPromptCipherHolder(
    coroutineLaunchContext: CoroutineLaunchContext,
) {
    private val expiryScope = CoroutineScope(SupervisorJob() + coroutineLaunchContext.io)
    private var heldCipher: HeldCipher? = null

    @Synchronized
    fun cipherFor(
        userId: String,
        createCipher: () -> Cipher?,
    ): Cipher? {
        val held = heldCipher
        if (held != null && held.userId == userId) {
            Timber.d("[CredMan] Reusing the system prompt cipher held since an earlier begin phase")
            return hold(userId, held.cipher)
        }
        discard()
        return createCipher()?.let { hold(userId, it) }
    }

    @Synchronized
    fun take(userId: String): Cipher? {
        val held = heldCipher ?: return null
        if (held.userId != userId) {
            Timber.w("[CredMan] The held system prompt cipher belongs to another account, discarding it")
            discard()
            return null
        }
        heldCipher = null
        return held.cipher
    }

    @Synchronized
    fun discard() {
        val held = heldCipher ?: return
        heldCipher = null
        invalidate(held.cipher)
    }

    fun invalidate(cipher: Cipher) {
        try {
            cipher.doFinal()
        } catch (_: Exception) {
            Timber.d("[CredMan] The system prompt cipher is closed without decrypting")
        }
    }

    private fun hold(
        userId: String,
        cipher: Cipher,
    ): Cipher {
        val held = HeldCipher(userId, cipher)
        heldCipher = held
        expiryScope.launch {
            delay(LIFETIME_MILLIS)
            discardExpired(held)
        }
        return cipher
    }

    @Synchronized
    private fun discardExpired(expired: HeldCipher) {
        if (heldCipher === expired) {
            Timber.d("[CredMan] The held system prompt cipher was not picked within its lifetime, discarding it")
            discard()
        }
    }

    private class HeldCipher(
        val userId: String,
        val cipher: Cipher,
    )

    companion object {
        internal const val LIFETIME_MILLIS = 60_000L
    }
}
