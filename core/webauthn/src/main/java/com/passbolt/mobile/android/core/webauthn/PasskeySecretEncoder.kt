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

import com.passbolt.mobile.android.core.webauthn.dto.PasskeyHmacCredentialsDto
import com.passbolt.mobile.android.core.webauthn.dto.PasskeySecretDto
import com.passbolt.mobile.android.core.webauthn.dto.PasskeySecretPasskeyDto
import kotlinx.serialization.json.Json

class PasskeySecretEncoder(
    private val json: Json,
) {
    fun encode(secret: NewPasskeySecret): String =
        json.encodeToString(
            PasskeySecretDto.serializer(),
            PasskeySecretDto(
                objectType = PasskeySecret.OBJECT_TYPE,
                resourceTypeSlug = PasskeySecret.RESOURCE_TYPE_SLUG,
                username = secret.username,
                passkey =
                    PasskeySecretPasskeyDto(
                        rpId = secret.rpId,
                        credentialId = secret.credentialId,
                        algorithm = Es256.COSE_ALGORITHM,
                        privateKey = secret.pkcs8PrivateKey.toBase64Url(),
                        userDisplayName = secret.userDisplayName,
                        hmacCredentials =
                            PasskeyHmacCredentialsDto(
                                algorithm = PasskeyHmacCredentials.HMAC_SHA256,
                                credWithUv = secret.credWithUv.toBase64Url(),
                                credWithoutUv = secret.credWithoutUv.toBase64Url(),
                            ),
                    ),
            ),
        )
}
