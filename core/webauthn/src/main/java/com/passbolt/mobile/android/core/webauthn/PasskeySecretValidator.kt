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

import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Invalid
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.CREDENTIAL_ID_MISMATCH
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.INVALID_HMAC_CREDENTIALS
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.INVALID_PRIVATE_KEY
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.MALFORMED
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.RELYING_PARTY_ID_MISMATCH
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.UNSUPPORTED_ALGORITHM
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Reason.USERNAME_MISMATCH
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Valid
import java.security.GeneralSecurityException
import java.security.PrivateKey

class PasskeySecretValidator(
    private val parser: PasskeySecretParser,
    private val es256: Es256,
) {
    fun validate(
        decryptedSecretJson: String,
        metadataUsername: String,
        metadataRpId: String,
        metadataCredentialId: String,
    ): PasskeySecretValidation =
        when (val parsed = parser.parse(decryptedSecretJson)) {
            is Parsed -> validate(parsed.options, metadataUsername, metadataRpId, metadataCredentialId)
            else -> Invalid(MALFORMED)
        }

    private fun validate(
        secret: PasskeySecret,
        metadataUsername: String,
        metadataRpId: String,
        metadataCredentialId: String,
    ): PasskeySecretValidation {
        val rejection =
            relyingPartyIdRejection(secret, metadataRpId)
                ?: credentialIdRejection(secret, metadataCredentialId)
                ?: usernameRejection(secret, metadataUsername)
                ?: algorithmRejection(secret)
        return if (rejection != null) Invalid(rejection) else keyMaterial(secret)
    }

    private fun relyingPartyIdRejection(
        secret: PasskeySecret,
        metadataRpId: String,
    ): Reason? = RELYING_PARTY_ID_MISMATCH.takeIf { secret.rpId != metadataRpId }

    private fun credentialIdRejection(
        secret: PasskeySecret,
        metadataCredentialId: String,
    ): Reason? = CREDENTIAL_ID_MISMATCH.takeIf { secret.credentialId != decodeOrNull(metadataCredentialId)?.toBase64Url() }

    private fun usernameRejection(
        secret: PasskeySecret,
        metadataUsername: String,
    ): Reason? = USERNAME_MISMATCH.takeIf { secret.username != metadataUsername }

    private fun algorithmRejection(secret: PasskeySecret): Reason? =
        UNSUPPORTED_ALGORITHM.takeIf { secret.algorithm != Es256.COSE_ALGORITHM }

    private fun keyMaterial(secret: PasskeySecret): PasskeySecretValidation {
        val privateKey = importP256PrivateKey(secret.privateKey) ?: return Invalid(INVALID_PRIVATE_KEY)
        val hmacCredentials = secret.hmacCredentials ?: return Valid(privateKey, null)
        val credWithUv = credWithUvOrNull(hmacCredentials)
        return if (credWithUv == null) Invalid(INVALID_HMAC_CREDENTIALS) else Valid(privateKey, credWithUv)
    }

    private fun importP256PrivateKey(encoded: String): PrivateKey? {
        val pkcs8Der = decodeOrNull(encoded) ?: return null
        val privateKey =
            try {
                es256.importPrivateKey(pkcs8Der)
            } catch (ignored: GeneralSecurityException) {
                null
            } finally {
                pkcs8Der.fill(0)
            }
        return privateKey?.takeIf(es256::isP256)
    }

    private fun credWithUvOrNull(credentials: PasskeyHmacCredentials): ByteArray? {
        if (credentials.algorithm != PasskeyHmacCredentials.HMAC_SHA256) return null
        val credWithoutUv = hmacSeedOrNull(credentials.credWithoutUv) ?: return null
        credWithoutUv.fill(0)
        return hmacSeedOrNull(credentials.credWithUv)
    }

    private fun hmacSeedOrNull(encoded: String): ByteArray? {
        val seed = decodeOrNull(encoded) ?: return null
        if (seed.size != HMAC_SEED_BYTES) {
            seed.fill(0)
            return null
        }
        return seed
    }

    private fun decodeOrNull(encoded: String): ByteArray? =
        try {
            decodeBase64Url(encoded)
        } catch (ignored: IllegalArgumentException) {
            null
        }

    private companion object {
        private const val HMAC_SEED_BYTES = 32
    }
}
