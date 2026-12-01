package com.passbolt.mobile.android.feature.resourceform.main

import com.passbolt.mobile.android.common.hash.MessageDigestHash
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.ResourceTypesUpdatesAdjacencyGraph
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.ADD_CUSTOM_FIELDS
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.ADD_METADATA_DESCRIPTION
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.ADD_NOTE
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.ADD_PASSWORD
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.ADD_PIN_CODE
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.ADD_TOTP
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.REMOVE_METADATA_DESCRIPTION
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.REMOVE_NOTE
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.REMOVE_PASSWORD
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.REMOVE_PIN_CODE
import com.passbolt.mobile.android.core.resourcetypes.graph.redesigned.UpdateAction.REMOVE_TOTP
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractorFactory
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase.Output.CreationContentType
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase.Output.NotPossibleNotCreateResource
import com.passbolt.mobile.android.domain.resources.usecase.GetEditContentTypeUseCase
import com.passbolt.mobile.android.domain.resources.usecase.db.GetLocalResourceUseCase
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.jsonmodel.delegates.SecretCustomFieldsModel
import com.passbolt.mobile.android.jsonmodel.delegates.TotpSecret
import com.passbolt.mobile.android.supportedresourceTypes.ContentType
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordAndDescription
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordDescriptionTotp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.Totp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5CustomFields
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Default
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5DefaultWithTotp
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Note
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PasswordString
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5PinCodeStandalone
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5TotpStandalone
import com.passbolt.mobile.android.ui.LeadingContentType
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.MetadataTypeModel
import com.passbolt.mobile.android.ui.OtpParseResult
import com.passbolt.mobile.android.ui.ResourceFormMode
import com.passbolt.mobile.android.ui.ResourceFormUiModel
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Metadata.ADDITIONAL_URIS
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Metadata.APPEARANCE
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Metadata.DESCRIPTION
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Secret.CUSTOM_FIELDS
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Secret.NOTE
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Secret.PASSWORD
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Secret.PIN_CODE
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Secret.TOTP
import kotlinx.coroutines.flow.single
import timber.log.Timber

/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2021 Passbolt SA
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
class ResourceModelHandler(
    private val getDefaultCreateContentTypeUseCase: GetDefaultCreateContentTypeUseCase,
    private val getEditContentTypeUseCase: GetEditContentTypeUseCase,
    private val resourceActionsGraph: ResourceTypesUpdatesAdjacencyGraph,
    private val getLocalResourceUseCase: GetLocalResourceUseCase,
    private val defaultValues: DefaultValues,
    private val secretPropertiesActionsInteractorFactory: SecretPropertiesActionsInteractorFactory,
    private val messageDigestHash: MessageDigestHash,
) {
    lateinit var resourceMetadata: MetadataJsonModel
    lateinit var resourceSecret: SecretJsonModel
    lateinit var metadataType: MetadataTypeModel
    lateinit var contentType: ContentType

    private var originalEditSecretFingerprint: String? = null

    suspend fun initializeModelForCreation(leadingContentType: LeadingContentType) {
        val initialContentTypeToCreate =
            getDefaultCreateContentTypeUseCase.execute(
                GetDefaultCreateContentTypeUseCase.Input(leadingContentType),
            )

        when (initialContentTypeToCreate) {
            is CreationContentType -> {
                contentType = initialContentTypeToCreate.contentType
                metadataType = initialContentTypeToCreate.metadataType

                resourceMetadata = MetadataJsonModel.empty()
                resourceSecret =
                    when (leadingContentType) {
                        LeadingContentType.TOTP -> SecretJsonModel.emptyTotp()
                        LeadingContentType.PASSWORD -> SecretJsonModel.emptyPassword()
                        LeadingContentType.CUSTOM_FIELDS -> SecretJsonModel.emptyCustomFields()
                        LeadingContentType.STANDALONE_NOTE -> SecretJsonModel.emptyDescription()
                        LeadingContentType.PIN_CODE -> SecretJsonModel.emptyPinCode()
                        LeadingContentType.PASSKEY -> error("Passkeys cannot be created in the app")
                    }

                Timber.d("Initialized creation model with content type: $contentType and metadata type: $metadataType")
            }
            NotPossibleNotCreateResource -> {
                Timber.e("Could not initialize model for creation with leading content type: $leadingContentType")
                error("Tried to create resource with unsupported leading content type: $leadingContentType")
            }
        }
    }

    @Throws(Exception::class)
    suspend fun initializeModelForEdition(existingResourceId: String) {
        try {
            // init resource
            val resource =
                getLocalResourceUseCase
                    .execute(
                        GetLocalResourceUseCase.Input(existingResourceId),
                    ).resource
            resourceMetadata = resource.metadataJsonModel

            // init model fields
            val initialEditContentType =
                getEditContentTypeUseCase.execute(
                    GetEditContentTypeUseCase.Input(resource.resourceTypeId),
                )
            contentType = initialEditContentType.contentType
            metadataType = initialEditContentType.metadataType

            // init secret
            val secretPropertiesActionsInteractor = secretPropertiesActionsInteractorFactory.create(resource)
            val secret = secretPropertiesActionsInteractor.provideDecryptedSecret().single()
            resourceSecret = (secret as SecretPropertyActionResult.Success<SecretJsonModel>).result
            originalEditSecretFingerprint = secretFingerprint(getResourceSecretWithRequiredFields())

            Timber.d("Initialized edition model with content type: $contentType and metadata type: $metadataType")
        } catch (e: Exception) {
            Timber.e(e, "Failed to initialize edition model")
            throw e
        }
    }

    fun applyModelChange(
        action: UpdateAction,
        change: (MetadataJsonModel, SecretJsonModel) -> Unit,
    ) {
        if (processContentTypeEvent(action)) {
            change(resourceMetadata, resourceSecret)
            ensureRequiredFieldsAreSet()
            ensureNoAdditionalFields()
        }
    }

    private fun ensureRequiredFieldsAreSet() {
        if (contentType.hasTotp() && resourceSecret.totp == null) {
            resourceSecret.totp =
                TotpSecret(
                    algorithm = OtpParseResult.OtpQr.Algorithm.DEFAULT.name,
                    digits = OtpParseResult.OtpQr.TotpQr.DEFAULT_DIGITS,
                    period = OtpParseResult.OtpQr.TotpQr.DEFAULT_PERIOD_SECONDS,
                    key = "",
                )
        }
        if (contentType.hasNote() && resourceSecret.description == null) {
            resourceSecret.description = ""
        }
        if (contentType.hasPassword() && resourceSecret.getPassword(contentType) == null) {
            resourceSecret.setPassword(contentType, "")
        }
        if (contentType.hasCustomFields() && resourceSecret.customFields == null) {
            resourceSecret.customFields = SecretCustomFieldsModel()
        }
        if (contentType.hasPinCode() && resourceSecret.pinCode == null) {
            resourceSecret.pinCode = ""
        }
    }

    private fun ensureNoAdditionalFields() {
        if (!contentType.hasTotp() && resourceSecret.totp != null) {
            resourceSecret.totp = null
        }
        if (!contentType.hasNote() && resourceSecret.description != null) {
            resourceSecret.description = null
        }
        if (!contentType.hasPassword() && resourceSecret.getPassword(contentType) != null) {
            resourceSecret.setPassword(contentType, null)
        }
        if (!contentType.hasCustomFields() && resourceSecret.customFields != null) {
            resourceSecret.customFields = null
        }
        if (!contentType.hasPinCode() && resourceSecret.pinCode != null) {
            resourceSecret.pinCode = null
        }
    }

    private fun processContentTypeEvent(action: UpdateAction): Boolean {
        val finalAction = mergeActions(action)
        val allowedActions = resourceActionsGraph.getUpdateActionsMetadata(contentType.slug).map { it.action }
        if (finalAction in allowedActions) {
            val currentContentType = ContentType.fromSlug(contentType.slug)
            contentType = resourceActionsGraph.getResourceTypeSlugAfterUpdate(contentType.slug, finalAction)
            if (contentType != currentContentType) {
                resourceSecret =
                    mapSecretModel(
                        resourceSecret,
                        currentContentType,
                        contentType,
                    )
            }
            Timber.d("Allowed action $finalAction. Current content type is: $contentType")
            return true
        }
        Timber.d("Action $finalAction is not allowed for content type $contentType")
        return false
    }

    // if changing from V5 string to JSON model - secret needs to me migrated to JSON object
    private fun mapSecretModel(
        model: SecretJsonModel,
        oldContentType: ContentType,
        newContentType: ContentType,
    ): SecretJsonModel =
        if (oldContentType == V5PasswordString) {
            when (newContentType) {
                V5DefaultWithTotp, V5Default -> SecretJsonModel.emptyJsonModel(model.password.orEmpty())
                else -> model
            }
        } else {
            model
        }

    private fun mergeActions(action: UpdateAction): UpdateAction {
        if (contentType in setOf(PasswordDescriptionTotp, V5DefaultWithTotp)) {
            if (action == REMOVE_PASSWORD && resourceHasNoNote()) {
                Timber.d("Merged REMOVE_PASSWORD into REMOVE_PASSWORD_AND_NOTE")
                return UpdateAction.REMOVE_PASSWORD_AND_NOTE
            }
            if (action == REMOVE_NOTE && resourceHasNoPassword()) {
                Timber.d("Merged REMOVE_NOTE into REMOVE_PASSWORD_AND_NOTE")
                return UpdateAction.REMOVE_PASSWORD_AND_NOTE
            }
        }
        return action
    }

    private fun resourceHasNoPassword(): Boolean = resourceSecret.getPassword(contentType).isNullOrBlank()

    private fun resourceHasNoNote(): Boolean = resourceSecret.description.isNullOrBlank()

    fun isSecretModified(): Boolean {
        val originalFingerprint =
            checkNotNull(originalEditSecretFingerprint) {
                "Secret modification tracking is available only after initialization for edition"
            }
        return secretFingerprint(getResourceSecretWithRequiredFields()) != originalFingerprint
    }

    private fun secretFingerprint(secret: SecretJsonModel): String = messageDigestHash.sha256(secret.json.orEmpty())

    @Suppress("CyclomaticComplexMethod")
    fun getResourceSecretWithRequiredFields(): SecretJsonModel =
        SecretJsonModel(resourceSecret.json).apply {
            when (contentType) {
                PasswordString, V5PasswordString, PasswordAndDescription, V5Default -> {
                    if (getPassword(contentType).isNullOrBlank()) {
                        setPassword(contentType, "")
                    }
                }
                Totp, V5TotpStandalone -> {
                    if (totp == null || totp?.key.isNullOrBlank()) {
                        Timber.e("Attempt to create or edit totp resource with empty totp")
                    }
                }
                PasswordDescriptionTotp, V5DefaultWithTotp -> {
                    if (getPassword(contentType).isNullOrBlank()) {
                        setPassword(contentType, "")
                    }
                    if (totp == null || totp?.key.isNullOrBlank()) {
                        Timber.e("Attempt to create or edit totp resource with empty totp")
                    }
                }
                V5CustomFields -> {
                    // only editing of custom fields - all required fields are there
                }
                V5Note -> {
                    if (description.isNullOrBlank()) {
                        description = ""
                    }
                }
                V5PinCodeStandalone -> {
                    if (pinCode.isNullOrBlank()) {
                        Timber.e("Attempt to create or edit pin code resource with empty pin code")
                    }
                }
                V5Passkey -> {
                    val secretPasskey = passkey
                    if (secretPasskey?.privateKey.isNullOrBlank() ||
                        secretPasskey?.rpId.isNullOrBlank() ||
                        secretPasskey?.credentialId.isNullOrBlank()
                    ) {
                        Timber.e("Attempt to edit passkey resource with missing private key or binding fields")
                    }
                }
            }
        }

    fun getResourceMetadataWithRequiredFields(): MetadataJsonModel =
        MetadataJsonModel(resourceMetadata.json).apply {
            if (name.isBlank()) {
                name = requireNotNull(defaultValues[DefaultValue.NAME])
            }
        }

    @Suppress("CyclomaticComplexMethod")
    fun getUiModel(mode: ResourceFormMode): ResourceFormUiModel {
        val contentTypeUpdateActions =
            resourceActionsGraph
                .getUpdateActionsMetadata(contentType.slug)
                .map { it.action }
        val leadingContentType = getLeadingContentType()

        return ResourceFormUiModel(
            leadingContentType = leadingContentType,
            supportedAdditionalSecrets =
                contentTypeUpdateActions.let {
                    val additionalSecrets = mutableListOf<ResourceFormUiModel.Secret>()
                    if (leadingContentType != LeadingContentType.TOTP &&
                        (it.contains(ADD_TOTP) || it.contains(REMOVE_TOTP))
                    ) {
                        additionalSecrets.add(TOTP)
                    }
                    if (leadingContentType != LeadingContentType.STANDALONE_NOTE &&
                        (it.contains(ADD_NOTE) || it.contains(REMOVE_NOTE))
                    ) {
                        additionalSecrets.add(NOTE)
                    }
                    if (leadingContentType != LeadingContentType.PASSWORD &&
                        (it.contains(ADD_PASSWORD) || it.contains(REMOVE_PASSWORD))
                    ) {
                        additionalSecrets.add(PASSWORD)
                    }
                    if (it.contains(ADD_CUSTOM_FIELDS) && mode !is ResourceFormMode.Create) {
                        additionalSecrets.add(CUSTOM_FIELDS)
                    }
                    if (leadingContentType != LeadingContentType.PIN_CODE &&
                        (it.contains(ADD_PIN_CODE) || it.contains(REMOVE_PIN_CODE))
                    ) {
                        additionalSecrets.add(PIN_CODE)
                    }
                    additionalSecrets
                },
            supportedMetadata =
                contentTypeUpdateActions.let {
                    val metadata = mutableListOf<ResourceFormUiModel.Metadata>()
                    if (it.contains(ADD_METADATA_DESCRIPTION) || it.contains(REMOVE_METADATA_DESCRIPTION)) {
                        metadata.add(DESCRIPTION)
                    }
                    if (it.contains(UpdateAction.EDIT_ADDITIONAL_URIS)) {
                        metadata.add(ADDITIONAL_URIS)
                    }
                    if (it.contains(UpdateAction.EDIT_APPEARANCE)) {
                        metadata.add(APPEARANCE)
                    }
                    metadata
                },
        )
    }

    private fun getLeadingContentType(): LeadingContentType =
        when (contentType) {
            in setOf(Totp, V5TotpStandalone) -> LeadingContentType.TOTP
            is V5CustomFields -> LeadingContentType.CUSTOM_FIELDS
            is V5Note -> LeadingContentType.STANDALONE_NOTE
            is V5PinCodeStandalone -> LeadingContentType.PIN_CODE
            is V5Passkey -> LeadingContentType.PASSKEY
            else -> LeadingContentType.PASSWORD
        }
}
