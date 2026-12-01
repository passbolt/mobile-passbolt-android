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

import com.passbolt.mobile.android.core.webauthn.ParseResult.Malformed
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.dto.PasskeyHmacCredentialsDto
import com.passbolt.mobile.android.core.webauthn.dto.PasskeySecretDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive

class PasskeySecretParser(
    private val requestJsonReader: RequestJsonReader,
    private val json: Json,
) {
    fun parse(decryptedSecretJson: String): ParseResult<PasskeySecret> =
        requestJsonReader.parse(decryptedSecretJson, JsonObject.serializer()) { members ->
            val passkeyMembers = members["passkey"] as? JsonObject
            if (passkeyMembers == null || isAlgorithmQuoted(passkeyMembers) || isHmacCredentialsNull(passkeyMembers)) {
                return@parse Malformed
            }
            val secret = json.decodeFromJsonElement(PasskeySecretDto.serializer(), members)
            if (secret.objectType != PasskeySecret.OBJECT_TYPE || secret.resourceTypeSlug != PasskeySecret.RESOURCE_TYPE_SLUG) {
                return@parse Malformed
            }
            val passkey = secret.passkey
            Parsed(
                PasskeySecret(
                    username = secret.username,
                    rpId = passkey.rpId,
                    credentialId = boundedBase64UrlOrNull(passkey.credentialId, CREDENTIAL_ID_MAX_BYTES) ?: return@parse Malformed,
                    algorithm = passkey.algorithm,
                    privateKey = passkey.privateKey,
                    hmacCredentials = passkey.hmacCredentials?.let(::hmacCredentials),
                ),
            )
        }

    private fun isAlgorithmQuoted(passkeyMembers: JsonObject): Boolean = (passkeyMembers[ALGORITHM] as? JsonPrimitive)?.isString == true

    private fun isHmacCredentialsNull(passkeyMembers: JsonObject): Boolean = passkeyMembers[HMAC_CREDENTIALS] is JsonNull

    private fun hmacCredentials(credentials: PasskeyHmacCredentialsDto) =
        PasskeyHmacCredentials(
            algorithm = credentials.algorithm,
            credWithUv = credentials.credWithUv,
            credWithoutUv = credentials.credWithoutUv,
        )

    private companion object {
        private const val ALGORITHM = "algorithm"
        private const val HMAC_CREDENTIALS = "hmac_credentials"
        private const val CREDENTIAL_ID_MAX_BYTES = 1023
    }
}
