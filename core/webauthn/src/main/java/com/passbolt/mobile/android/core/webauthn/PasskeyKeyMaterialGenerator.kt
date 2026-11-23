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

package com.passbolt.mobile.android.core.webauthn

import java.security.KeyPair
import java.security.KeyPairGenerator
import java.security.SecureRandom
import java.security.spec.ECGenParameterSpec

class PasskeyKeyMaterialGenerator(
    private val secureRandom: SecureRandom,
) {
    fun generateKeyPair(): KeyPair =
        KeyPairGenerator
            .getInstance(Es256.KEY_ALGORITHM)
            .apply { initialize(ECGenParameterSpec(Es256.CURVE), secureRandom) }
            .generateKeyPair()

    fun generateCredentialId(): ByteArray = ByteArray(CREDENTIAL_ID_BYTES).also { secureRandom.nextBytes(it) }

    fun generateHmacSeed(): ByteArray = ByteArray(HMAC_SEED_BYTES).also { secureRandom.nextBytes(it) }

    private companion object {
        private const val CREDENTIAL_ID_BYTES = 32
        private const val HMAC_SEED_BYTES = 32
    }
}
