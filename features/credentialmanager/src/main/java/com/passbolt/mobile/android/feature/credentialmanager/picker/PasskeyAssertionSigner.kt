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

package com.passbolt.mobile.android.feature.credentialmanager.picker

import com.passbolt.mobile.android.common.extension.erase
import com.passbolt.mobile.android.core.webauthn.AssertionResponseBuilder
import com.passbolt.mobile.android.core.webauthn.ParseResult.Malformed
import com.passbolt.mobile.android.core.webauthn.ParseResult.Parsed
import com.passbolt.mobile.android.core.webauthn.ParseResult.RelyingPartyIdMissing
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteria
import com.passbolt.mobile.android.core.webauthn.PasskeyRequestOptions
import com.passbolt.mobile.android.core.webauthn.PasskeyRequestOptionsParser
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Invalid
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidation.Valid
import com.passbolt.mobile.android.core.webauthn.PasskeySecretValidator
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller
import com.passbolt.mobile.android.core.webauthn.decodeBase64Url
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractorFactory
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.DecryptionFailure
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.FetchFailure
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.Success
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult.Unauthorized
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.CallerVerifier
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidate
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyMatcher
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.MalformedRequest
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.NoLongerMatching
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.Signed
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.RELYING_PARTY_NOT_ALLOWED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_DECRYPTION_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_VALIDATION_FAILURE
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.flow.single
import timber.log.Timber

internal class PasskeyAssertionSigner(
    private val passkeyRequestOptionsParser: PasskeyRequestOptionsParser,
    private val passkeyCandidatesProvider: PasskeyCandidatesProvider,
    private val passkeyMatcher: PasskeyMatcher,
    private val callerVerifier: CallerVerifier,
    private val secretPropertiesActionsInteractorFactory: SecretPropertiesActionsInteractorFactory,
    private val passkeySecretValidator: PasskeySecretValidator,
    private val assertionResponseBuilder: AssertionResponseBuilder,
) {
    suspend fun sign(
        resourceId: String,
        requestJson: String,
        suppliedClientDataHash: ByteArray?,
        callerIdentity: CallerIdentity,
    ): PasskeyAssertion =
        when (val parsed = passkeyRequestOptionsParser.parse(requestJson, callerIdentity.caller)) {
            is Parsed -> sign(resourceId, parsed.options, suppliedClientDataHash, callerIdentity)
            RelyingPartyIdMissing -> {
                Timber.w("[CredMan] Assertion refused: the get request names no relying party id")
                Refused(RELYING_PARTY_NOT_ALLOWED)
            }
            Malformed -> {
                Timber.w("[CredMan] Assertion cancelled: the get request is malformed")
                MalformedRequest
            }
        }

    private suspend fun sign(
        resourceId: String,
        options: PasskeyRequestOptions,
        suppliedClientDataHash: ByteArray?,
        callerIdentity: CallerIdentity,
    ): PasskeyAssertion {
        val candidate = matchingPasskey(resourceId, options) ?: return NoLongerMatching
        if (!callerVerifier.isAllowed(options.rpId, callerIdentity)) {
            Timber.w("[CredMan] Assertion refused: the caller may not use passkeys for the relying party")
            return Refused(RELYING_PARTY_NOT_ALLOWED)
        }
        return when (val secret = decryptedSecret(candidate.resource)) {
            is DecryptedSecret.Unavailable -> Refused(secret.failure)
            is DecryptedSecret.Available ->
                validateAndSign(candidate, options, secret.json, suppliedClientDataHash, callerIdentity.caller)
        }
    }

    private suspend fun matchingPasskey(
        resourceId: String,
        options: PasskeyRequestOptions,
    ): PasskeyCandidate? {
        val candidate = passkeyCandidatesProvider.passkeyById(resourceId)
        if (candidate == null) {
            Timber.w("[CredMan] Assertion cancelled: the passkey is no longer held locally")
            return null
        }
        val criteria = PasskeyMatchCriteria(options.rpId.lowercase(), options.allowedCredentialIds)
        if (!passkeyMatcher.matches(candidate, criteria)) {
            Timber.w("[CredMan] Assertion cancelled: the passkey no longer matches the get request")
            return null
        }
        return candidate
    }

    private suspend fun decryptedSecret(resource: ResourceUiModel): DecryptedSecret {
        Timber.d("[CredMan] Fetching the passkey secret")
        val result = secretPropertiesActionsInteractorFactory.create(resource).provideDecryptedSecret().single()
        return when (result) {
            is Success -> {
                Timber.d("[CredMan] Passkey secret fetched and decrypted")
                DecryptedSecret.Available(result.result.json.orEmpty())
            }
            is FetchFailure -> {
                Timber.e("[CredMan] Assertion refused: the passkey secret could not be fetched")
                DecryptedSecret.Unavailable(SECRET_FETCH_FAILURE)
            }
            is DecryptionFailure -> {
                Timber.e("[CredMan] Assertion refused: the passkey secret could not be decrypted")
                DecryptedSecret.Unavailable(SECRET_DECRYPTION_FAILURE)
            }
            is Unauthorized -> {
                Timber.e("[CredMan] Assertion refused: the session is not valid to fetch the passkey secret")
                DecryptedSecret.Unavailable(SECRET_FETCH_FAILURE)
            }
        }
    }

    private fun validateAndSign(
        candidate: PasskeyCandidate,
        options: PasskeyRequestOptions,
        decryptedSecretJson: String,
        suppliedClientDataHash: ByteArray?,
        caller: WebAuthnCaller,
    ): PasskeyAssertion {
        val validation =
            passkeySecretValidator.validate(
                decryptedSecretJson = decryptedSecretJson,
                metadataRpId = candidate.rpId,
                metadataCredentialId = candidate.credentialId,
            )
        return when (validation) {
            is Invalid -> {
                Timber.e("[CredMan] Assertion refused: the passkey secret failed validation, %s", validation.reason)
                Refused(SECRET_VALIDATION_FAILURE)
            }
            is Valid -> signWith(validation, candidate, options, suppliedClientDataHash, caller)
        }
    }

    private fun signWith(
        validation: Valid,
        candidate: PasskeyCandidate,
        options: PasskeyRequestOptions,
        suppliedClientDataHash: ByteArray?,
        caller: WebAuthnCaller,
    ): PasskeyAssertion =
        try {
            val responseJson =
                assertionResponseBuilder.build(
                    options = options,
                    caller = caller,
                    credentialId = decodeBase64Url(candidate.credentialId),
                    userHandle = decodeBase64Url(candidate.userHandle),
                    privateKey = validation.privateKey,
                    suppliedClientDataHash = suppliedClientDataHash,
                )
            Timber.d("[CredMan] Assertion signed, returning the response")
            Signed(responseJson)
        } finally {
            validation.credWithUv?.erase()
        }

    private sealed interface DecryptedSecret {
        class Available(
            val json: String,
        ) : DecryptedSecret

        data class Unavailable(
            val failure: PasskeyFailure,
        ) : DecryptedSecret
    }
}
