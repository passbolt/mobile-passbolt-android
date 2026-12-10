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
import com.passbolt.mobile.android.core.webauthn.dto.AuthenticationExtensionsClientInputsDto
import com.passbolt.mobile.android.core.webauthn.dto.PublicKeyCredentialCreationOptionsDto
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import timber.log.Timber

class PasskeyCreationOptionsParser(
    private val requestJsonReader: RequestJsonReader,
    private val passkeyPrfRequestParser: PasskeyPrfRequestParser,
) {
    fun parse(
        requestJson: String,
        caller: WebAuthnCaller,
    ): ParseResult<PasskeyCreationOptions> =
        requestJsonReader.parse(requestJson, PublicKeyCredentialCreationOptionsDto.serializer()) { options ->
            val requestedRpId =
                when (val result = relyingPartyId(options.rp.id, caller)) {
                    is Parsed -> result.options
                    Malformed -> return@parse Malformed
                    RelyingPartyIdMissing -> return@parse RelyingPartyIdMissing
                }
            val rpId = storableRelyingPartyIdOrNull(requestedRpId)
            if (rpId == null) {
                Timber.w("[CredMan] The relying party id of the creation request is not a host name that can be stored")
                return@parse Malformed
            }
            Parsed(
                PasskeyCreationOptions(
                    rpId = rpId,
                    requestedRpId = requestedRpId,
                    rpName = options.rp.name,
                    userHandle = boundedBase64UrlOrNull(options.user.id, USER_HANDLE_MAX_BYTES) ?: return@parse Malformed,
                    userName = options.user.name,
                    userDisplayName = options.user.displayName,
                    challenge = boundedBase64UrlOrNull(options.challenge, CHALLENGE_MAX_BYTES) ?: return@parse Malformed,
                    algorithms = options.pubKeyCredParams.orEmpty().map { it.alg },
                    excludedCredentialIds =
                        options.excludeCredentials.orEmpty().map {
                            boundedBase64UrlOrNull(it.id, CREDENTIAL_ID_MAX_BYTES) ?: return@parse Malformed
                        },
                    prf = passkeyPrfRequestParser.forRegistration(options.extensions),
                    hasPrfAlreadyHashed = passkeyPrfRequestParser.hasAlreadyHashedMember(options.extensions),
                    isCrossPlatformAuthenticatorRequired = options.authenticatorSelection?.authenticatorAttachment == "cross-platform",
                    isLargeBlobRequired = isLargeBlobRequired(options.extensions),
                ),
            )
        }

    private fun isLargeBlobRequired(extensions: AuthenticationExtensionsClientInputsDto?): Boolean =
        (extensions?.largeBlob as? JsonObject)?.get("support") == JsonPrimitive("required")

    private companion object {
        private const val USER_HANDLE_MAX_BYTES = 64
        private const val CREDENTIAL_ID_MAX_BYTES = 1023
        private const val CHALLENGE_MAX_BYTES = 4096
    }
}
