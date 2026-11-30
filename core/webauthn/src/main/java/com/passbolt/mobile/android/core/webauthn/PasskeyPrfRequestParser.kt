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

import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.Invalid
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.NotRequested
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.NotSupported
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.Requested
import com.passbolt.mobile.android.core.webauthn.dto.AuthenticationExtensionsClientInputsDto
import com.passbolt.mobile.android.core.webauthn.dto.AuthenticationExtensionsPrfInputsDto
import com.passbolt.mobile.android.core.webauthn.dto.AuthenticationExtensionsPrfValuesDto
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonNull
import kotlinx.serialization.json.JsonPrimitive
import timber.log.Timber

class PasskeyPrfRequestParser(
    private val json: Json,
) {
    internal fun forRegistration(extensions: AuthenticationExtensionsClientInputsDto?): PasskeyPrfRequest {
        val prf = requestedPrf(extensions) ?: return NotRequested
        val inputs = inputsOrNull(prf) ?: return Invalid
        return if (inputs.evalByCredential != null) NotSupported else requested(inputs.eval, emptyMap())
    }

    internal fun forAssertion(
        extensions: AuthenticationExtensionsClientInputsDto?,
        allowedCredentialIds: List<String>,
    ): PasskeyPrfRequest {
        val prf = requestedPrf(extensions) ?: return NotRequested
        val inputs = inputsOrNull(prf) ?: return Invalid
        val evalByCredential = inputs.evalByCredential.orEmpty()
        return if (evalByCredential.isNotEmpty() && allowedCredentialIds.isEmpty()) {
            NotSupported
        } else {
            requested(inputs.eval, valuesByCredentialOrNull(evalByCredential, allowedCredentialIds))
        }
    }

    internal fun hasAlreadyHashedMember(extensions: AuthenticationExtensionsClientInputsDto?): Boolean {
        val member = extensions?.prfAlreadyHashed
        return member != null && member !is JsonNull && member != JsonPrimitive(false)
    }

    private fun requestedPrf(extensions: AuthenticationExtensionsClientInputsDto?): JsonElement? =
        extensions?.prf?.takeUnless { it is JsonNull }

    private fun inputsOrNull(prf: JsonElement): AuthenticationExtensionsPrfInputsDto? =
        try {
            json.decodeFromJsonElement(AuthenticationExtensionsPrfInputsDto.serializer(), prf)
        } catch (ignored: IllegalArgumentException) {
            Timber.w("[CredMan] The PRF extension of the request could not be read")
            null
        }

    private fun requested(
        eval: AuthenticationExtensionsPrfValuesDto?,
        evalByCredential: Map<String, PasskeyPrfValues>?,
    ): PasskeyPrfRequest {
        val evalValues = eval?.let(::valuesOrNull)
        val isEvalInvalid = eval != null && evalValues == null
        return if (evalByCredential == null || isEvalInvalid) Invalid else Requested(evalValues, evalByCredential)
    }

    private fun valuesByCredentialOrNull(
        evalByCredential: Map<String, AuthenticationExtensionsPrfValuesDto>,
        allowedCredentialIds: List<String>,
    ): Map<String, PasskeyPrfValues>? =
        evalByCredential
            .mapNotNull { (credentialId, values) -> entryOrNull(credentialId, values, allowedCredentialIds) }
            .toMap()
            .takeIf { it.size == evalByCredential.size }

    private fun entryOrNull(
        credentialId: String,
        values: AuthenticationExtensionsPrfValuesDto,
        allowedCredentialIds: List<String>,
    ): Pair<String, PasskeyPrfValues>? {
        val allowedCredentialId = boundedBase64UrlOrNull(credentialId, CREDENTIAL_ID_MAX_BYTES)?.takeIf { it in allowedCredentialIds }
        val prfValues = valuesOrNull(values)
        if (allowedCredentialId == null) {
            Timber.w("[CredMan] An evalByCredential key of the request is not an allowed credential")
        }
        return if (allowedCredentialId == null || prfValues == null) null else allowedCredentialId to prfValues
    }

    private fun valuesOrNull(values: AuthenticationExtensionsPrfValuesDto): PasskeyPrfValues? {
        val first = decodeOrNull(values.first)
        val second = values.second?.let(::decodeOrNull)
        val isSecondInvalid = values.second != null && second == null
        return if (first == null || isSecondInvalid) null else PasskeyPrfValues(first, second)
    }

    private fun decodeOrNull(encoded: String): ByteArray? =
        try {
            decodeBase64Url(encoded)
        } catch (ignored: IllegalArgumentException) {
            Timber.w("[CredMan] A PRF input of the request is not base64url")
            null
        }

    private companion object {
        private const val CREDENTIAL_ID_MAX_BYTES = 1023
    }
}
