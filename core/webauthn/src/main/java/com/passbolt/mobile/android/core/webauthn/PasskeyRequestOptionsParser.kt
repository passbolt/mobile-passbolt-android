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
import com.passbolt.mobile.android.core.webauthn.ParseResult.RelyingPartyIdMissing
import com.passbolt.mobile.android.core.webauthn.dto.PublicKeyCredentialRequestOptionsDto

class PasskeyRequestOptionsParser(
    private val requestJsonReader: RequestJsonReader,
    private val passkeyPrfRequestParser: PasskeyPrfRequestParser,
) {
    fun parse(
        requestJson: String,
        caller: WebAuthnCaller,
    ): ParseResult<PasskeyRequestOptions> =
        requestJsonReader.parse(requestJson, PublicKeyCredentialRequestOptionsDto.serializer()) { options ->
            val rpId =
                when (val result = relyingPartyId(options.rpId, caller)) {
                    is Parsed -> result.options
                    Malformed -> return@parse Malformed
                    RelyingPartyIdMissing -> return@parse RelyingPartyIdMissing
                }
            val allowedCredentialIds =
                options.allowCredentials.orEmpty().map {
                    boundedBase64UrlOrNull(it.id, CREDENTIAL_ID_MAX_BYTES) ?: return@parse Malformed
                }
            Parsed(
                PasskeyRequestOptions(
                    rpId = rpId,
                    challenge = boundedBase64UrlOrNull(options.challenge, CHALLENGE_MAX_BYTES) ?: return@parse Malformed,
                    allowedCredentialIds = allowedCredentialIds,
                    prf = passkeyPrfRequestParser.forAssertion(options.extensions, allowedCredentialIds),
                    hasPrfAlreadyHashed = passkeyPrfRequestParser.hasAlreadyHashedMember(options.extensions),
                ),
            )
        }

    private companion object {
        private const val CREDENTIAL_ID_MAX_BYTES = 1023
        private const val CHALLENGE_MAX_BYTES = 4096
    }
}
