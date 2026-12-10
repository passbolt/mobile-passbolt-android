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

import com.passbolt.mobile.android.core.webauthn.dto.AuthenticationExtensionsClientOutputsDto
import com.passbolt.mobile.android.core.webauthn.dto.AuthenticatorAttestationResponseDto
import com.passbolt.mobile.android.core.webauthn.dto.CredentialPropertiesOutputDto
import java.security.PublicKey

class RegistrationResponseBuilder(
    private val authenticatorDataEncoder: AuthenticatorDataEncoder,
    private val collectedClientDataEncoder: CollectedClientDataEncoder,
    private val attestationObjectEncoder: AttestationObjectEncoder,
    private val es256: Es256,
    private val publicKeyCredentialJsonBuilder: PublicKeyCredentialJsonBuilder,
) {
    fun build(
        options: PasskeyCreationOptions,
        caller: WebAuthnCaller,
        aaguid: ByteArray,
        credentialId: ByteArray,
        publicKey: PublicKey,
        prf: PasskeyPrfOutput? = null,
    ): String {
        val authenticatorData =
            authenticatorDataEncoder.forRegistration(
                rpId = options.requestedRpId,
                aaguid = aaguid,
                credentialId = credentialId,
                cosePublicKey = es256.coseEncodedPublicKey(publicKey),
            )
        val clientDataJson = collectedClientDataEncoder.forRegistration(options.challenge, caller)
        return publicKeyCredentialJsonBuilder.build(
            credentialId = credentialId,
            clientExtensionResults =
                AuthenticationExtensionsClientOutputsDto(
                    credProps = CredentialPropertiesOutputDto(rk = true),
                    prf = prf?.toDto(),
                ),
            response =
                AuthenticatorAttestationResponseDto(
                    clientDataJson = clientDataJson.toBase64Url(),
                    attestationObject = attestationObjectEncoder.none(authenticatorData).toBase64Url(),
                    transports = TRANSPORTS,
                    authenticatorData = authenticatorData.toBase64Url(),
                    publicKeyAlgorithm = Es256.COSE_ALGORITHM,
                    publicKey = publicKey.encoded.toBase64Url(),
                ),
            responseSerializer = AuthenticatorAttestationResponseDto.serializer(),
        )
    }

    private companion object {
        private val TRANSPORTS = listOf("internal", "hybrid")
    }
}
