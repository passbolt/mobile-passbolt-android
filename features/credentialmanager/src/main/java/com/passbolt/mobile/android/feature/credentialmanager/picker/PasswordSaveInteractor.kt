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
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase.Output.CreationContentType
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase.Output.NotPossibleNotCreateResource
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.AndroidApp
import com.passbolt.mobile.android.feature.credentialmanager.PasswordRequestTarget.WebOrigin
import com.passbolt.mobile.android.feature.credentialmanager.originHost
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveDeletedMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveMetadataKeyToTrust
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveRefused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveTypeNoLongerOffered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.Saved
import com.passbolt.mobile.android.feature.credentialmanager.toPasswordRequestTarget
import com.passbolt.mobile.android.supportedresourceTypes.ContentType
import com.passbolt.mobile.android.ui.LeadingContentType.PASSWORD
import com.passbolt.mobile.android.ui.MetadataJsonModel
import kotlinx.coroutines.flow.single
import timber.log.Timber

internal class PasswordSaveInteractor(
    private val resourceAccessInteractor: ResourceAccessInteractor,
    private val getDefaultCreateContentTypeUseCase: GetDefaultCreateContentTypeUseCase,
    private val resourceCreateActionsInteractor: ResourceCreateActionsInteractor,
) {
    suspend fun save(
        userName: String,
        password: String,
        callerIdentity: CallerIdentity,
    ): PasswordSaveResult {
        if (!resourceAccessInteractor.canCreateResource(folderId = null)) {
            Timber.w("[CredMan] Password save refused: the selected account cannot create resources at the root")
            return SaveRefused(PASSWORD_SAVE_FAILED)
        }
        val target = callerIdentity.caller.toPasswordRequestTarget()
        // blocked until autofill for native app support is added
        if (target is AndroidApp) {
            Timber.w("[CredMan] Password save refused: the caller is a native app")
            return SaveRefused(PASSWORD_SAVE_FAILED)
        }
        val defaultType = getDefaultCreateContentTypeUseCase.execute(GetDefaultCreateContentTypeUseCase.Input(PASSWORD))
        return when (defaultType) {
            is CreationContentType -> save(defaultType.contentType, userName, password, target)
            NotPossibleNotCreateResource -> {
                Timber.w("[CredMan] Password save refused: no password type can be created with the current settings")
                SaveRefused(PASSWORD_SAVE_FAILED)
            }
        }
    }

    private suspend fun save(
        contentType: ContentType,
        userName: String,
        password: String,
        target: PasswordRequestTarget,
    ): PasswordSaveResult {
        Timber.d("[CredMan] Creating the password resource")
        val result =
            resourceCreateActionsInteractor
                .createGenericResource(
                    contentType = contentType,
                    resourceParentFolderId = null,
                    metadataJsonModel = passwordMetadata(contentType, userName, target),
                    secretJsonModel = passwordSecret(contentType, password),
                ).single()
        logCreationOutcome(result)
        return when (result) {
            is Success -> Saved
            is CannotCreateWithCurrentConfig -> SaveTypeNoLongerOffered
            is MetadataKeyModified -> SaveMetadataKeyToTrust(result.keyToTrust)
            is MetadataKeyDeleted -> SaveDeletedMetadataKey(result.deletedKey)
            is Failure,
            is CryptoFailure,
            is JsonSchemaValidationFailure,
            is Unauthorized,
            is MetadataKeyVerificationFailure,
            is FetchFailure,
            is ShareFailure,
            is SimulateShareFailure,
            is PermissionsDrifted,
            -> SaveRefused(PASSWORD_SAVE_FAILED)
        }
    }

    private fun logCreationOutcome(result: ResourceCreateActionResult) {
        when (result) {
            is Success ->
                Timber.d("[CredMan] Password resource created on the server, confirming the save to the caller")
            is Failure ->
                Timber.e("[CredMan] Password resource creation failed on the server or the network")
            is CryptoFailure ->
                Timber.e("[CredMan] Password resource creation failed: encryption failure")
            is JsonSchemaValidationFailure ->
                Timber.e("[CredMan] Password resource creation failed: schema validation of the %s", result.entity)
            is CannotCreateWithCurrentConfig ->
                Timber.w("[CredMan] Password resource not created: the password type is no longer offered, cancelling")
            is Unauthorized ->
                Timber.e("[CredMan] Password resource creation failed: the session is not valid")
            is MetadataKeyModified ->
                Timber.w("[CredMan] Password resource not created: the metadata key changed and has to be trusted first")
            is MetadataKeyDeleted ->
                Timber.w("[CredMan] Password resource not created: the trusted metadata key was deleted and this has to be confirmed first")
            is MetadataKeyVerificationFailure ->
                Timber.e("[CredMan] Password resource creation failed: the metadata key could not be verified")
            is FetchFailure, is ShareFailure, is SimulateShareFailure ->
                Timber.e("[CredMan] Password resource created but sharing it with the folder recipients failed")
            is PermissionsDrifted ->
                Timber.e("[CredMan] Password resource created but the folder permissions drifted")
        }
    }

    private fun passwordMetadata(
        contentType: ContentType,
        userName: String,
        target: PasswordRequestTarget,
    ): MetadataJsonModel =
        MetadataJsonModel.empty().apply {
            name = resourceName(target)
            if (userName.isNotBlank()) {
                username = userName
            }
            setMainUri(contentType, target.uri)
        }

    private fun resourceName(target: PasswordRequestTarget): String =
        when (target) {
            is WebOrigin -> originHost(target.origin) ?: target.origin
            is AndroidApp -> target.packageName
        }

    private fun passwordSecret(
        contentType: ContentType,
        password: String,
    ): SecretJsonModel = SecretJsonModel.emptyPassword().apply { setPassword(contentType, password) }
}
