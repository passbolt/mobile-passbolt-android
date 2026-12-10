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

import java.io.ByteArrayOutputStream

class AuthenticatorDataEncoder {
    fun forRegistration(
        rpId: String,
        aaguid: ByteArray,
        credentialId: ByteArray,
        cosePublicKey: ByteArray,
    ): ByteArray {
        require(aaguid.size == AAGUID_BYTES) { "AAGUID must be $AAGUID_BYTES bytes" }
        require(credentialId.size <= CREDENTIAL_ID_MAX_BYTES) { "Credential id must be at most $CREDENTIAL_ID_MAX_BYTES bytes" }
        return ByteArrayOutputStream()
            .apply {
                write(rpId.toByteArray(Charsets.UTF_8).sha256())
                write(REGISTRATION_FLAGS)
                write(zeroSignCount())
                write(aaguid)
                write(credentialId.size shr Byte.SIZE_BITS)
                write(credentialId.size and BYTE_MASK)
                write(credentialId)
                write(cosePublicKey)
            }.toByteArray()
    }

    fun forAssertion(rpId: String): ByteArray =
        ByteArrayOutputStream()
            .apply {
                write(rpId.toByteArray(Charsets.UTF_8).sha256())
                write(ASSERTION_FLAGS)
                write(zeroSignCount())
            }.toByteArray()

    private fun zeroSignCount() = ByteArray(SIGN_COUNT_BYTES)

    private companion object {
        private const val FLAG_USER_PRESENT = 0x01
        private const val FLAG_USER_VERIFIED = 0x04
        private const val FLAG_BACKUP_ELIGIBLE = 0x08
        private const val FLAG_BACKED_UP = 0x10
        private const val FLAG_ATTESTED_CREDENTIAL_DATA = 0x40
        private const val ASSERTION_FLAGS =
            FLAG_USER_PRESENT or FLAG_USER_VERIFIED or FLAG_BACKUP_ELIGIBLE or FLAG_BACKED_UP
        private const val REGISTRATION_FLAGS = ASSERTION_FLAGS or FLAG_ATTESTED_CREDENTIAL_DATA
        private const val SIGN_COUNT_BYTES = 4
        private const val AAGUID_BYTES = 16
        private const val CREDENTIAL_ID_MAX_BYTES = 1023
        private const val BYTE_MASK = 0xFF
    }
}
