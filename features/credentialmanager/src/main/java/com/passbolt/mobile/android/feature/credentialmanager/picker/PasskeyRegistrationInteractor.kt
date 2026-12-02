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
import com.passbolt.mobile.android.core.webauthn.NewPasskeySecret
import com.passbolt.mobile.android.core.webauthn.PassboltAaguid
import com.passbolt.mobile.android.core.webauthn.PasskeyCreationOptions
import com.passbolt.mobile.android.core.webauthn.PasskeyKeyMaterialGenerator
import com.passbolt.mobile.android.core.webauthn.PasskeyMatchCriteria
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfEvaluator
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfOutput
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.Invalid
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.NotRequested
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.NotSupported
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfRequest.Requested
import com.passbolt.mobile.android.core.webauthn.PasskeyPrfValues
import com.passbolt.mobile.android.core.webauthn.PasskeySecretEncoder
import com.passbolt.mobile.android.core.webauthn.RegistrationResponseBuilder
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.NativeApp
import com.passbolt.mobile.android.core.webauthn.toBase64Url
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.CannotCreateWithCurrentConfig
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.CryptoFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Failure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.FetchFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.JsonSchemaValidationFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyDeleted
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyModified
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.MetadataKeyVerificationFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.PermissionsDrifted
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.ShareFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.SimulateShareFailure
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Success
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionResult.Unauthorized
import com.passbolt.mobile.android.domain.resources.actions.ResourceCreateActionsInteractor
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.CallerVerifier
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.Accepted
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.AlgorithmNotSupported
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.CrossPlatformAuthenticatorRequired
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.LargeBlobRequired
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.Malformed
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.NotAccepted
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIdIsPublicSuffix
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIdMissing
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestCheck.RelyingPartyIsOwnServer
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCreationRequestChecker
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.CREATION_OPTIONS_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.OWN_SERVER_REFUSED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEYS_DISABLED_BY_ADMINISTRATOR
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_ALREADY_EXISTS
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_INVALID
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.RELYING_PARTY_NOT_ALLOWED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.DeletedMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.MalformedRequest
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.MetadataKeyToTrust
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.TypeNoLongerOffered
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.MetadataPasskeyModel
import kotlinx.coroutines.flow.single
import timber.log.Timber
import java.net.URI
import java.net.URISyntaxException
import java.security.PrivateKey
import java.security.PublicKey

internal class PasskeyRegistrationInteractor(
    private val isPasskeyProviderEnabledUseCase: IsPasskeyProviderEnabledUseCase,
    private val passkeyCreationRequestChecker: PasskeyCreationRequestChecker,
    private val callerVerifier: CallerVerifier,
    private val passkeyCandidatesProvider: PasskeyCandidatesProvider,
    private val resourceAccessInteractor: ResourceAccessInteractor,
    private val passkeyKeyMaterialGenerator: PasskeyKeyMaterialGenerator,
    private val passkeySecretEncoder: PasskeySecretEncoder,
    private val resourceCreateActionsInteractor: ResourceCreateActionsInteractor,
    private val registrationResponseBuilder: RegistrationResponseBuilder,
    private val passkeyPrfEvaluator: PasskeyPrfEvaluator,
) {
    suspend fun register(
        requestJson: String,
        callerIdentity: CallerIdentity,
    ): PasskeyRegistrationResult =
        if (isPasskeyProviderEnabledUseCase.execute(Unit).isEnabled) {
            checkAndRegister(requestJson, callerIdentity)
        } else {
            Timber.w("[CredMan] Registration refused: passkeys are turned off by the server administrator")
            Refused(PASSKEYS_DISABLED_BY_ADMINISTRATOR)
        }

    private suspend fun checkAndRegister(
        requestJson: String,
        callerIdentity: CallerIdentity,
    ): PasskeyRegistrationResult =
        when (val check = passkeyCreationRequestChecker.check(requestJson, callerIdentity.caller)) {
            is Accepted -> {
                logPrfRequest(check.options)
                register(check.options, callerIdentity)
            }
            is NotAccepted -> refusal(check)
        }

    fun requestRefusal(
        requestJson: String,
        callerIdentity: CallerIdentity,
    ): PasskeyRegistrationResult? =
        when (val check = passkeyCreationRequestChecker.check(requestJson, callerIdentity.caller)) {
            is Accepted -> null
            is NotAccepted -> refusal(check)
        }

    private fun refusal(check: NotAccepted): PasskeyRegistrationResult =
        when (check) {
            RelyingPartyIdMissing -> {
                Timber.w("[CredMan] Registration refused: the creation request names no relying party id")
                Refused(RELYING_PARTY_NOT_ALLOWED)
            }
            RelyingPartyIdIsPublicSuffix -> {
                Timber.w("[CredMan] Registration refused: the relying party id of the creation request is a public suffix")
                Refused(RELYING_PARTY_NOT_ALLOWED)
            }
            AlgorithmNotSupported -> {
                Timber.w("[CredMan] Registration refused: the creation request accepts no ES256 algorithm")
                Refused(CREATION_OPTIONS_NOT_SUPPORTED)
            }
            CrossPlatformAuthenticatorRequired -> {
                Timber.w("[CredMan] Registration refused: the creation request asks for a cross-platform authenticator")
                Refused(CREATION_OPTIONS_NOT_SUPPORTED)
            }
            LargeBlobRequired -> {
                Timber.w("[CredMan] Registration refused: the creation request requires a large blob")
                Refused(CREATION_OPTIONS_NOT_SUPPORTED)
            }
            RelyingPartyIsOwnServer -> {
                Timber.w("[CredMan] Registration refused: the relying party is the selected account's server")
                Refused(OWN_SERVER_REFUSED)
            }
            Malformed -> {
                Timber.w("[CredMan] Registration cancelled: the creation request is malformed")
                MalformedRequest
            }
        }

    private fun logPrfRequest(options: PasskeyCreationOptions) {
        when (val prf = options.prf) {
            NotRequested -> Timber.d("[CredMan] The creation request does not ask for PRF")
            is Requested -> Timber.d("[CredMan] The creation request asks for PRF (inputs: %b)", prf.eval != null)
            NotSupported, Invalid -> Timber.d("[CredMan] The creation request asks for PRF with an input that will be refused")
        }
        if (options.hasPrfAlreadyHashed) {
            Timber.w("[CredMan] The creation request carries prfAlreadyHashed, it is ignored and the input is hashed")
        }
    }

    private suspend fun register(
        options: PasskeyCreationOptions,
        callerIdentity: CallerIdentity,
    ): PasskeyRegistrationResult {
        val refusal = firstRefusal(options, callerIdentity)
        return if (refusal == null) {
            createAndAttest(options, callerIdentity.caller)
        } else {
            Timber.w("[CredMan] Registration refused: %s", refusal)
            Refused(refusal)
        }
    }

    private suspend fun firstRefusal(
        options: PasskeyCreationOptions,
        callerIdentity: CallerIdentity,
    ): PasskeyFailure? =
        when {
            !callerVerifier.isAllowed(options.rpId, callerIdentity) -> RELYING_PARTY_NOT_ALLOWED
            options.prf == NotSupported -> PRF_REQUEST_NOT_SUPPORTED
            options.prf == Invalid -> PRF_REQUEST_INVALID
            isExcludedCredentialHeld(options) -> PASSKEY_ALREADY_EXISTS
            !canCreateAtRoot() -> PASSKEY_SAVE_FAILED
            else -> null
        }

    private suspend fun isExcludedCredentialHeld(options: PasskeyCreationOptions): Boolean =
        options.excludedCredentialIds.isNotEmpty() &&
            passkeyCandidatesProvider
                .passkeysMatching(PasskeyMatchCriteria(options.rpId, options.excludedCredentialIds))
                .isNotEmpty()

    private suspend fun canCreateAtRoot(): Boolean =
        resourceAccessInteractor.canCreateV5Resource(folderId = null).also { isAllowed ->
            if (!isAllowed) {
                Timber.w("[CredMan] The selected account cannot create resources at the root")
            }
        }

    private suspend fun createAndAttest(
        options: PasskeyCreationOptions,
        caller: WebAuthnCaller,
    ): PasskeyRegistrationResult {
        val keyPair = passkeyKeyMaterialGenerator.generateKeyPair()
        val credentialId = passkeyKeyMaterialGenerator.generateCredentialId()
        val credWithUv = passkeyKeyMaterialGenerator.generateHmacSeed()
        return try {
            val storedCredentialId = credentialId.toBase64Url()
            val storedUsername = storedText(options.userName.orEmpty())
            val metadata = passkeyMetadata(options, caller, storedCredentialId, storedUsername)
            val secret = passkeySecret(options, storedCredentialId, storedUsername, keyPair.private, credWithUv)
            Timber.d("[CredMan] Key material generated, creating the passkey resource")
            when (val creation = createResource(metadata, secret)) {
                is Success -> registered(options, caller, credentialId, keyPair.public, credWithUv)
                is CannotCreateWithCurrentConfig -> TypeNoLongerOffered
                is MetadataKeyModified -> MetadataKeyToTrust(creation.keyToTrust)
                is MetadataKeyDeleted -> DeletedMetadataKey(creation.deletedKey)
                is Failure,
                is CryptoFailure,
                is JsonSchemaValidationFailure,
                is Unauthorized,
                is MetadataKeyVerificationFailure,
                is FetchFailure,
                is ShareFailure,
                is SimulateShareFailure,
                is PermissionsDrifted,
                -> Refused(PASSKEY_SAVE_FAILED)
            }
        } finally {
            credWithUv.erase()
        }
    }

    private fun registered(
        options: PasskeyCreationOptions,
        caller: WebAuthnCaller,
        credentialId: ByteArray,
        publicKey: PublicKey,
        credWithUv: ByteArray,
    ): PasskeyRegistrationResult {
        val prf = prfOutput(options.prf, credWithUv)
        return try {
            Registered(
                registrationResponseBuilder.build(
                    options = options,
                    caller = caller,
                    aaguid = PassboltAaguid.bytes(),
                    credentialId = credentialId,
                    publicKey = publicKey,
                    prf = prf,
                ),
            ).also { Timber.d("[CredMan] Registration response built, returning the passkey to the caller") }
        } finally {
            prf?.results?.erase()
        }
    }

    private fun prfOutput(
        request: PasskeyPrfRequest,
        credWithUv: ByteArray,
    ): PasskeyPrfOutput? =
        when (request) {
            is Requested -> PasskeyPrfOutput(enabled = true, results = request.eval?.let { prfResultsOrNull(credWithUv, it) })
            NotRequested, NotSupported, Invalid -> null
        }

    private fun prfResultsOrNull(
        credWithUv: ByteArray,
        values: PasskeyPrfValues,
    ): PasskeyPrfValues? =
        try {
            val results = passkeyPrfEvaluator.evaluate(credWithUv, values)
            Timber.d("[CredMan] PRF requested, output computed for the new passkey (second input: %b)", values.second != null)
            results
        } catch (exception: IllegalArgumentException) {
            Timber.e(exception, "[CredMan] The PRF output could not be computed, the passkey is returned without it")
            null
        }

    private suspend fun createResource(
        metadata: MetadataJsonModel,
        secret: SecretJsonModel,
    ): ResourceCreateActionResult {
        val result =
            resourceCreateActionsInteractor
                .createGenericResource(
                    contentType = V5Passkey,
                    resourceParentFolderId = null,
                    metadataJsonModel = metadata,
                    secretJsonModel = secret,
                ).single()
        logCreationOutcome(result)
        return result
    }

    private fun logCreationOutcome(result: ResourceCreateActionResult) {
        when (result) {
            is Success ->
                Timber.d("[CredMan] Passkey resource created on the server, building the registration response")
            is Failure ->
                Timber.e("[CredMan] Passkey resource creation failed on the server or the network")
            is CryptoFailure ->
                Timber.e("[CredMan] Passkey resource creation failed: encryption failure")
            is JsonSchemaValidationFailure ->
                Timber.e("[CredMan] Passkey resource creation failed: schema validation of the %s", result.entity)
            is CannotCreateWithCurrentConfig ->
                Timber.w("[CredMan] Passkey resource not created: the passkey type is no longer offered, cancelling")
            is Unauthorized ->
                Timber.e("[CredMan] Passkey resource creation failed: the session is not valid")
            is MetadataKeyModified ->
                Timber.w("[CredMan] Passkey resource not created: the metadata key changed and has to be trusted first")
            is MetadataKeyDeleted ->
                Timber.w("[CredMan] Passkey resource not created: the trusted metadata key was deleted and this has to be confirmed first")
            is MetadataKeyVerificationFailure ->
                Timber.e("[CredMan] Passkey resource creation failed: the metadata key could not be verified")
            is FetchFailure, is ShareFailure, is SimulateShareFailure ->
                Timber.e("[CredMan] Passkey resource created but sharing it with the folder recipients failed")
            is PermissionsDrifted ->
                Timber.e("[CredMan] Passkey resource created but the folder permissions drifted")
        }
    }

    private fun passkeyMetadata(
        options: PasskeyCreationOptions,
        caller: WebAuthnCaller,
        storedCredentialId: String,
        storedUsername: String,
    ): MetadataJsonModel =
        MetadataJsonModel.empty().apply {
            name = resourceName(options)
            username = storedUsername
            uris = listOf(passkeyUri(options, caller))
            passkey =
                MetadataPasskeyModel(
                    rpId = options.rpId,
                    credentialId = storedCredentialId,
                    userHandle = options.userHandle,
                    prfSupport = true,
                )
        }

    private fun passkeyUri(
        options: PasskeyCreationOptions,
        caller: WebAuthnCaller,
    ): String =
        when (caller) {
            is Browser -> pageOrigin(caller.origin) ?: relyingPartyUri(options)
            is NativeApp -> relyingPartyUri(options)
        }

    private fun relyingPartyUri(options: PasskeyCreationOptions): String = "$RELYING_PARTY_URI_SCHEME${options.rpId}"

    private fun pageOrigin(origin: String): String? {
        val uri =
            try {
                URI(origin)
            } catch (_: URISyntaxException) {
                null
            }
        val scheme = uri?.scheme
        val host = uri?.host
        if (uri == null || scheme == null || host == null) {
            Timber.w("[CredMan] The origin of the calling page has no host, the passkey uri is built from the relying party id")
            return null
        }
        val port = if (uri.port == NO_PORT) "" else ":${uri.port}"
        return "${scheme.lowercase()}://${host.lowercase()}$port"
    }

    private fun resourceName(options: PasskeyCreationOptions): String = storedText(options.rpName.orEmpty()).ifBlank { options.rpId }

    private fun storedText(text: String): String {
        val stored = text.cutAtGraphemeBoundary(STORED_TEXT_MAX_CODE_POINTS)
        if (stored.length != text.length) {
            Timber.d("[CredMan] A name of the creation request is longer than the stored limit, it is stored cut")
        }
        return stored
    }

    private fun storedDisplayNameOrNull(options: PasskeyCreationOptions): String? =
        options.userDisplayName?.ifEmpty { null }?.let(::storedText)

    private fun passkeySecret(
        options: PasskeyCreationOptions,
        storedCredentialId: String,
        storedUsername: String,
        privateKey: PrivateKey,
        credWithUv: ByteArray,
    ): SecretJsonModel {
        val pkcs8PrivateKey = privateKey.encoded
        val credWithoutUv = passkeyKeyMaterialGenerator.generateHmacSeed()
        return try {
            SecretJsonModel(
                passkeySecretEncoder.encode(
                    NewPasskeySecret(
                        username = storedUsername,
                        rpId = options.rpId,
                        credentialId = storedCredentialId,
                        userDisplayName = storedDisplayNameOrNull(options),
                        pkcs8PrivateKey = pkcs8PrivateKey,
                        credWithUv = credWithUv,
                        credWithoutUv = credWithoutUv,
                    ),
                ),
            )
        } finally {
            pkcs8PrivateKey.erase()
            credWithoutUv.erase()
        }
    }

    private companion object {
        private const val RELYING_PARTY_URI_SCHEME = "https://"
        private const val NO_PORT = -1
        private const val STORED_TEXT_MAX_CODE_POINTS = 255
    }
}
