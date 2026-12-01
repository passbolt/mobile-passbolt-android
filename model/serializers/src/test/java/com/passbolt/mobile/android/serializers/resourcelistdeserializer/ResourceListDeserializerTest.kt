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

package com.passbolt.mobile.android.serializers.resourcelistdeserializer

import com.google.common.truth.Truth.assertThat
import com.google.gson.Gson
import com.google.gson.reflect.TypeToken
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.resourcetypes.usecase.GetLocalResourceTypesUseCase
import com.passbolt.mobile.android.domain.resourcetypes.usecase.GetResourceTypeIdToSlugMappingUseCase
import com.passbolt.mobile.android.dto.response.MetadataKeyTypeDto
import com.passbolt.mobile.android.dto.response.PermissionDto
import com.passbolt.mobile.android.dto.response.ResourceResponseDto
import com.passbolt.mobile.android.dto.response.ResourceResponseV4Dto
import com.passbolt.mobile.android.dto.response.ResourceResponseV5Dto
import com.passbolt.mobile.android.serializers.gson.MetadataDecryptor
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
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5TotpStandalone
import com.passbolt.mobile.android.ui.ResourceTypeModel
import net.jimblackler.jsonschemafriend.SchemaStore
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.inject
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.stub
import java.util.UUID

@Suppress("LargeClass")
class ResourceListDeserializerTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(resourceListDeserializationTestModule)
        }

    private val gson: Gson by inject()

    @Before
    fun setup() {
        mockGetSelectedAccountUseCase.stub {
            on { execute(Unit) } doReturn GetSelectedAccountUseCase.Output("selectedAccountId")
        }
        mockGetLocalResourceTypesUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetLocalResourceTypesUseCase.Output(
                    listOf(
                        ResourceTypeModel(UUID.randomUUID(), PasswordString.slug, "", deleted = null),
                        ResourceTypeModel(UUID.randomUUID(), V5PasswordString.slug, "", deleted = null),
                        ResourceTypeModel(UUID.randomUUID(), PasswordAndDescription.slug, "", deleted = null),
                        ResourceTypeModel(UUID.randomUUID(), V5Default.slug, "", deleted = null),
                        ResourceTypeModel(UUID.randomUUID(), Totp.slug, "", deleted = null),
                        ResourceTypeModel(UUID.randomUUID(), V5TotpStandalone.slug, "", deleted = null),
                        ResourceTypeModel(UUID.randomUUID(), PasswordDescriptionTotp.slug, "", deleted = null),
                        ResourceTypeModel(UUID.randomUUID(), V5CustomFields.slug, "", deleted = null),
                        ResourceTypeModel(UUID.randomUUID(), V5Note.slug, "", deleted = null),
                    ),
                ),
            )
        }
        mockJSFSchemaRepository.stub {
            on { schemaForResource(PasswordString.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/password-string-resource-schema.json"),
                )
            on { schemaForResource(V5PasswordString.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-password-string-resource-schema.json"),
                )
            on { schemaForResource(PasswordAndDescription.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/password-and-description-resource-schema.json"),
                )
            on { schemaForResource(V5Default.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-default-resource-schema.json"),
                )
            on { schemaForResource(PasswordDescriptionTotp.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/password-description-totp-resource-schema.json"),
                )
            on { schemaForResource(V5DefaultWithTotp.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-default-with-totp-resource-schema.json"),
                )
            on { schemaForResource(Totp.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/totp-resource-schema.json"),
                )
            on { schemaForResource(V5TotpStandalone.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-totp-standalone-resource-schema.json"),
                )
            on { schemaForResource(V5CustomFields.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-custom-fields-resource-schema.json"),
                )
            on { schemaForResource(V5Note.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-note-resource-schema.json"),
                )
            on { schemaForResource(V5Passkey.slug) } doReturn
                SchemaStore().loadSchema(
                    this::class.java.getResource("/v5-passkey-resource-schema.json"),
                )
        }
    }

    @Test
    fun `resources with invalid fields for password string type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to PasswordString.slug),
                ),
            )
        }

        val invalidResources =
            listOf(
                resourceWithNameOfLength(
                    PASSWORD_STRING_NAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUriOfLength(
                    PASSWORD_STRING_URI_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithDescriptionOfLength(
                    PASSWORD_STRING_DESCRIPTION_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUsernameOfLength(
                    PASSWORD_STRING_USERNAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
            )

        val listJson = gson.toJson(invalidResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).isEmpty()
    }

    @Test
    fun `resources with invalid fields for v5 password string type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5PasswordString.slug),
                ),
            )
        }

        val invalidResources =
            listOf(
                resourceWithNameOfLength(
                    PASSWORD_STRING_NAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUriOfLength(
                    PASSWORD_STRING_URI_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithDescriptionOfLength(
                    PASSWORD_STRING_DESCRIPTION_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUsernameOfLength(
                    PASSWORD_STRING_USERNAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
            )

        val listJson = gson.toJson(invalidResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).isEmpty()
    }

    @Test
    fun `resources with invalid fields for password and description type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to PasswordAndDescription.slug),
                ),
            )
        }
        val invalidResources =
            listOf(
                resourceWithNameOfLength(
                    PASSWORD_AND_DESCRIPTION_NAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUriOfLength(
                    PASSWORD_AND_DESCRIPTION_URI_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUsernameOfLength(
                    PASSWORD_AND_DESCRIPTION_USERNAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
            )

        val listJson = gson.toJson(invalidResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).isEmpty()
    }

    @Test
    fun `resources with invalid fields for v5 default type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5Default.slug),
                ),
            )
        }
        val invalidResources =
            listOf(
                resourceWithNameOfLength(
                    PASSWORD_AND_DESCRIPTION_NAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUriOfLength(
                    PASSWORD_AND_DESCRIPTION_URI_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUsernameOfLength(
                    PASSWORD_AND_DESCRIPTION_USERNAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
            )

        val listJson = gson.toJson(invalidResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).isEmpty()
    }

    @Test
    fun `resources with invalid fields for totp type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to Totp.slug),
                ),
            )
        }
        val invalidResources =
            listOf(
                resourceWithNameOfLength(
                    TOTP_NAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUriOfLength(
                    TOTP_URI_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
            )

        val listJson = gson.toJson(invalidResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).isEmpty()
    }

    @Test
    fun `resources with invalid fields for v5 totp standalone type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5TotpStandalone.slug),
                ),
            )
        }
        val invalidResources =
            listOf(
                resourceWithNameOfLength(
                    TOTP_NAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUriOfLength(
                    TOTP_URI_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
            )

        val listJson = gson.toJson(invalidResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).isEmpty()
    }

    @Test
    fun `resources with invalid fields for password description totp type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to PasswordDescriptionTotp.slug),
                ),
            )
        }
        val invalidResources =
            listOf(
                resourceWithNameOfLength(
                    PASSWORD_DESCRIPTION_TOTP_NAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUriOfLength(
                    PASSWORD_DESCRIPTION_TOTP_URI_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUsernameOfLength(
                    PASSWORD_DESCRIPTION_TOTP_USERNAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
            )

        val listJson = gson.toJson(invalidResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).isEmpty()
    }

    @Test
    fun `resources with invalid fields for v5 default with totp type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5DefaultWithTotp.slug),
                ),
            )
        }
        val invalidResources =
            listOf(
                resourceWithNameOfLength(
                    PASSWORD_DESCRIPTION_TOTP_NAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUriOfLength(
                    PASSWORD_DESCRIPTION_TOTP_URI_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUsernameOfLength(
                    PASSWORD_DESCRIPTION_TOTP_USERNAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
            )

        val listJson = gson.toJson(invalidResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).isEmpty()
    }

    @Test
    fun `resources with invalid fields for v5 custom fields type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5CustomFields.slug),
                ),
            )
        }
        val invalidResources =
            listOf(
                resourceWithNameOfLength(
                    V5_CUSTOM_FIELDS_NAME_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithUriOfLength(
                    V5_CUSTOM_FIELDS_URI_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
                resourceWithDescriptionOfLength(
                    V5_CUSTOM_FIELDS_DESCRIPTION_MAX_LENGTH + 1,
                    testedResourceTypeUuid,
                ),
            )

        val listJson = gson.toJson(invalidResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).isEmpty()
    }

    @Test
    fun `optional fields should pass validation`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to PasswordAndDescription.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV4Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    description = null,
                    resourceFolderId = null,
                    name = "",
                    uri = null,
                    username = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                ),
            )

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList.size).isEqualTo(1)
    }

    @Test
    fun `resource with valid fields for password string type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to PasswordString.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV4Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    description = null,
                    resourceFolderId = null,
                    name = "",
                    uri = null,
                    username = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                ),
            )

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `resource with valid fields for v5 password string type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5PasswordString.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV5Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    resourceFolderId = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                    metadataKeyType = MetadataKeyTypeDto.SHARED,
                    metadata = "encrypted metadata",
                    metadataKeyId = UUID.randomUUID(),
                ),
            )
        mockMetadataDecryptor.stub {
            on { decryptMetadata(any()) }.doReturn(
                MetadataDecryptor.Output.Success(
                    """
                    {
                        "object_type": "PASSBOLT_RESOURCE_METADATA",
                        "name": "name",
                        "uris": ["uri1"],
                        "username": "username",
                        "description": "description"
                    }
                    """.trimIndent(),
                ),
            )
        }

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `resources with valid fields for password and description type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to PasswordAndDescription.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV4Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    description = null,
                    resourceFolderId = null,
                    name = "",
                    uri = null,
                    username = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                ),
            )

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `resources with valid fields for v5 default type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5Default.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV5Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    resourceFolderId = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                    metadataKeyType = MetadataKeyTypeDto.SHARED,
                    metadata = "encrypted metadata",
                    metadataKeyId = UUID.randomUUID(),
                ),
            )
        mockMetadataDecryptor.stub {
            on { decryptMetadata(any()) }.doReturn(
                MetadataDecryptor.Output.Success(
                    """
                    {
                        "object_type": "PASSBOLT_RESOURCE_METADATA",
                        "name": "name",
                        "uris": ["uri1"],
                        "username": "username",
                        "description": "description"
                    }
                    """.trimIndent(),
                ),
            )
        }

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `v5 resource with null icon value should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5Default.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV5Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    resourceFolderId = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                    metadataKeyType = MetadataKeyTypeDto.SHARED,
                    metadata = "encrypted metadata",
                    metadataKeyId = UUID.randomUUID(),
                ),
            )
        mockMetadataDecryptor.stub {
            on { decryptMetadata(any()) }.doReturn(
                MetadataDecryptor.Output.Success(
                    """
                    {
                        "object_type": "PASSBOLT_RESOURCE_METADATA",
                        "name": "name",
                        "uris": ["uri1"],
                        "username": "username",
                        "description": "description",
                        "icon": {
                            "type": "passbolt-icon-set",
                            "value": null,
                            "background_color": null
                        }
                    }
                    """.trimIndent(),
                ),
            )
        }

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `v5 resource with integer icon value should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5Default.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV5Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    resourceFolderId = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                    metadataKeyType = MetadataKeyTypeDto.SHARED,
                    metadata = "encrypted metadata",
                    metadataKeyId = UUID.randomUUID(),
                ),
            )
        mockMetadataDecryptor.stub {
            on { decryptMetadata(any()) }.doReturn(
                MetadataDecryptor.Output.Success(
                    """
                    {
                        "object_type": "PASSBOLT_RESOURCE_METADATA",
                        "name": "name",
                        "uris": ["uri1"],
                        "username": "username",
                        "description": "description",
                        "icon": {
                            "type": "passbolt-icon-set",
                            "value": 5,
                            "background_color": null
                        }
                    }
                    """.trimIndent(),
                ),
            )
        }

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `resources with valid fields for totp type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to Totp.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV4Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    description = null,
                    resourceFolderId = null,
                    name = "",
                    uri = null,
                    username = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                ),
            )

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `resources with valid fields for v5 totp standalone type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5TotpStandalone.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV5Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    resourceFolderId = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                    metadataKeyType = MetadataKeyTypeDto.SHARED,
                    metadata = "encrypted metadata",
                    metadataKeyId = UUID.randomUUID(),
                ),
            )
        mockMetadataDecryptor.stub {
            on { decryptMetadata(any()) }.doReturn(
                MetadataDecryptor.Output.Success(
                    """
                    {
                        "object_type": "PASSBOLT_RESOURCE_METADATA",
                        "name": "name",
                        "uris": ["uri1"],
                        "username": "username",
                        "description": "description"
                    }
                    """.trimIndent(),
                ),
            )
        }

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `resources with valid fields for password description totp type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to PasswordDescriptionTotp.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV4Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    description = null,
                    resourceFolderId = null,
                    name = "",
                    uri = null,
                    username = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                ),
            )

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `resources with valid fields for v5 default with totp type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5DefaultWithTotp.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV5Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    resourceFolderId = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                    metadataKeyType = MetadataKeyTypeDto.SHARED,
                    metadata = "encrypted metadata",
                    metadataKeyId = UUID.randomUUID(),
                ),
            )
        mockMetadataDecryptor.stub {
            on { decryptMetadata(any()) }.doReturn(
                MetadataDecryptor.Output.Success(
                    """
                    {
                        "object_type": "PASSBOLT_RESOURCE_METADATA",
                        "name": "name",
                        "uris": ["uri1"],
                        "username": "username",
                        "description": "description"
                    }
                    """.trimIndent(),
                ),
            )
        }

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `resources with valid fields for v5 custom fields type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5CustomFields.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV5Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    resourceFolderId = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                    metadataKeyType = MetadataKeyTypeDto.SHARED,
                    metadata = "encrypted metadata",
                    metadataKeyId = UUID.randomUUID(),
                ),
            )
        mockMetadataDecryptor.stub {
            on { decryptMetadata(any()) }.doReturn(
                MetadataDecryptor.Output.Success(
                    """
                    {
                        "object_type": "PASSBOLT_RESOURCE_METADATA",
                        "name": "name",
                        "uris": ["uri1"],
                        "username": "username",
                        "description": "description",
                        "custom_fields": [
                            {
                                "id": "550e8400-e29b-41d4-a716-446655440000",
                                "type": "text",
                                "metadata_key": "text",
                                "metadata_value": "value1"
                            },
                            {
                                "id": "550e8400-e29b-41d4-a716-446655440001",
                                "type": "password",
                                "metadata_key": "password",
                                "metadata_value": "value2"
                            },
                            {
                                "id": "550e8400-e29b-41d4-a716-446655440002",
                                "type": "boolean",
                                "metadata_key": "boolean",
                                "metadata_value": true
                            },
                            {
                                "id": "550e8400-e29b-41d4-a716-446655440003",
                                "type": "number",
                                "metadata_key": "number",
                                "metadata_value": 8080
                            },
                            {
                                "id": "550e8400-e29b-41d4-a716-446655440003",
                                "type": "uri",
                                "metadata_key": "uri",
                                "metadata_value": "https://passbolt.com"
                            }
                        ]
                    }
                    """.trimIndent(),
                ),
            )
        }

        val listJson = gson.toJson(validResources)
        val resulList =
            gson.fromJson<List<ResourceResponseDto>>(
                listJson,
                object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
            )

        assertThat(resulList).hasSize(1)
        assertThat(resulList[0].id).isEqualTo(validResources[0].id)
    }

    @Test
    fun `resources with invalid fields for v5 passkey type should be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5Passkey.slug),
                ),
            )
        }
        val resources =
            listOf(
                ResourceResponseV5Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    resourceFolderId = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                    metadataKeyType = MetadataKeyTypeDto.SHARED,
                    metadata = "encrypted metadata",
                    metadataKeyId = UUID.randomUUID(),
                ),
            )
        val invalidMetadata =
            listOf(
                passkeyMetadata(name = null),
                passkeyMetadata(username = null),
                passkeyMetadata(username = "null"),
                passkeyMetadata(objectType = "\"PASSBOLT_SECRET_DATA\""),
                passkeyMetadata(rpId = null),
                passkeyMetadata(rpId = "null"),
                passkeyMetadata(rpId = "\"\""),
                passkeyMetadata(rpId = "\"Example.com\""),
                passkeyMetadata(rpId = "\"https://example.com\""),
                passkeyMetadata(rpId = "\"example.com/login\""),
                passkeyMetadata(rpId = "\"example.com:8443\""),
                passkeyMetadata(rpId = "\"${"a".repeat(V5_PASSKEY_RP_ID_MAX_LENGTH + 1)}\""),
                passkeyMetadata(rpId = "\"192.168.0.1\""),
                passkeyMetadata(rpId = "\"example.com.\""),
                passkeyMetadata(rpId = "\"-example.com\""),
                passkeyMetadata(rpId = "\"example-.com\""),
                passkeyMetadata(rpId = "\"example.c_m\""),
                passkeyMetadata(rpId = "\"example.123\""),
                passkeyMetadata(rpId = "\"${"a".repeat(V5_PASSKEY_RP_ID_LABEL_MAX_LENGTH + 1)}.com\""),
                passkeyMetadata(uris = """["${"a".repeat(V5_PASSKEY_URI_MAX_LENGTH + 1)}"]"""),
                passkeyMetadata(uris = List(V5_PASSKEY_URIS_MAX_ITEMS + 1) { "\"https://example.com\"" }.joinToString(",", "[", "]")),
                passkeyMetadata(credentialId = null),
                passkeyMetadata(credentialId = "\"${"a".repeat(V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH - 1)}\""),
                passkeyMetadata(credentialId = "\"${"a".repeat(V5_PASSKEY_CREDENTIAL_ID_MAX_LENGTH + 1)}\""),
                passkeyMetadata(credentialId = "\"Y3JlZGVudGlhbC1pZC0wMQ==\""),
                passkeyMetadata(credentialId = "\"Y3JlZGVudGlhbC1pZC0wM+/\""),
                passkeyMetadata(credentialId = "\"${"a".repeat(V5_PASSKEY_CREDENTIAL_ID_UNDECODABLE_LENGTH)}\""),
                passkeyMetadata(userHandle = null),
                passkeyMetadata(userHandle = "null"),
                passkeyMetadata(userHandle = "\"${"a".repeat(V5_PASSKEY_USER_HANDLE_MIN_LENGTH - 1)}\""),
                passkeyMetadata(userHandle = "\"${"a".repeat(V5_PASSKEY_USER_HANDLE_MAX_LENGTH + 1)}\""),
                passkeyMetadata(userHandle = "\"dXNlci1oYW5kbGU=\""),
                passkeyMetadata(userHandle = "\"${"a".repeat(V5_PASSKEY_USER_HANDLE_UNDECODABLE_LENGTH)}\""),
                passkeyMetadata(prfSupport = null),
                passkeyMetadata(prfSupport = "\"true\""),
                passkeyMetadata(prfSupport = "1"),
                passkeyMetadata(prfSupport = "null"),
                passkeyMetadata(passkey = null),
                passkeyMetadata(passkey = "null"),
                passkeyMetadata(passkey = "\"example.com\""),
                passkeyMetadata(passkey = "[]"),
                passkeyMetadata(passkey = "{}"),
            )

        val results =
            invalidMetadata.map { metadata ->
                mockMetadataDecryptor.stub {
                    on { decryptMetadata(any()) }.doReturn(MetadataDecryptor.Output.Success(metadata))
                }
                gson.fromJson<List<ResourceResponseDto>>(
                    gson.toJson(resources),
                    object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
                )
            }

        assertThat(results.flatten()).isEmpty()
    }

    @Test
    fun `resources with valid fields for v5 passkey type should not be filtered`() {
        mockIdToSlugMappingUseCase.stub {
            on { execute(Unit) }.doReturn(
                GetResourceTypeIdToSlugMappingUseCase.Output(
                    mapOf(testedResourceTypeUuid to V5Passkey.slug),
                ),
            )
        }
        val validResources =
            listOf(
                ResourceResponseV5Dto(
                    id = UUID.randomUUID(),
                    resourceTypeId = testedResourceTypeUuid,
                    resourceFolderId = null,
                    permission = PermissionDto(UUID.randomUUID(), 1, "", UUID.randomUUID(), "", UUID.randomUUID(), "", ""),
                    favorite = null,
                    modified = "",
                    tags = emptyList(),
                    permissions = emptyList(),
                    expired = null,
                    metadataKeyType = MetadataKeyTypeDto.SHARED,
                    metadata = "encrypted metadata",
                    metadataKeyId = UUID.randomUUID(),
                ),
            )
        val validMetadata =
            listOf(
                """
                {
                    "object_type": "PASSBOLT_RESOURCE_METADATA",
                    "resource_type_id": "$testedResourceTypeUuid",
                    "name": "Example",
                    "username": "ada@example.com",
                    "uris": ["https://login.example.com", "android://com.example.app"],
                    "description": "description",
                    "icon": {"type": "keepass-icon-set", "value": 7, "background_color": "#FF0000"},
                    "passkey": {
                        "rp_id": "example.com",
                        "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ",
                        "user_handle": "dXNlci1oYW5kbGU",
                        "prf_support": false
                    }
                }
                """.trimIndent(),
                """
                {
                    "object_type": "PASSBOLT_RESOURCE_METADATA",
                    "resource_type_id": "c7a0a0f4-6f6b-5b4e-9f0d-3a1e2b9c4d50",
                    "name": "example.com",
                    "username": "alice@example.com",
                    "passkey": {
                        "rp_id": "example.com",
                        "credential_id": "yuDS1TCepE-VXzAgRc2VJw",
                        "user_handle": "tgxcV0RS0EwaVt_lsRJB63GS0tUJcLPeJz5o2rlkG8M",
                        "prf_support": true
                    },
                    "uris": ["https://login.example.com"]
                }
                """.trimIndent(),
                passkeyMetadata(),
                passkeyMetadata(username = "\"\""),
                passkeyMetadata(objectType = "\"PASSBOLT_RESOURCE_METADATA\""),
                passkeyMetadata(rpId = "\"login.example.com\""),
                passkeyMetadata(rpId = "\"localhost\""),
                passkeyMetadata(rpId = "\"_dmarc.example.com\""),
                passkeyMetadata(rpId = "\"xn--bcher-kva.example\""),
                passkeyMetadata(rpId = "\"${"a".repeat(V5_PASSKEY_RP_ID_LABEL_MAX_LENGTH)}.com\""),
                passkeyMetadata(uris = null),
                passkeyMetadata(uris = "null"),
                passkeyMetadata(uris = "[]"),
                passkeyMetadata(uris = """["http://example.com", "example.com/login"]"""),
                passkeyMetadata(uris = """["${"a".repeat(V5_PASSKEY_URI_MAX_LENGTH)}"]"""),
                passkeyMetadata(userHandle = "\"${"a".repeat(V5_PASSKEY_USER_HANDLE_MIN_LENGTH)}\""),
                passkeyMetadata(userHandle = "\"${"a".repeat(V5_PASSKEY_USER_HANDLE_MIN_LENGTH + 1)}\""),
                passkeyMetadata(userHandle = "\"${"a".repeat(V5_PASSKEY_USER_HANDLE_MIN_LENGTH + 2)}\""),
                passkeyMetadata(userHandle = "\"${"a".repeat(V5_PASSKEY_USER_HANDLE_MAX_LENGTH)}\""),
                passkeyMetadata(credentialId = "\"${"a".repeat(V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH)}\""),
                passkeyMetadata(credentialId = "\"${"a".repeat(V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH + 1)}\""),
                passkeyMetadata(credentialId = "\"${"a".repeat(V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH + 2)}\""),
                passkeyMetadata(credentialId = "\"${"a".repeat(V5_PASSKEY_CREDENTIAL_ID_MAX_LENGTH)}\""),
                passkeyMetadata(prfSupport = "true"),
                passkeyMetadata(prfSupport = "false"),
            )

        val results =
            validMetadata.map { metadata ->
                mockMetadataDecryptor.stub {
                    on { decryptMetadata(any()) }.doReturn(MetadataDecryptor.Output.Success(metadata))
                }
                gson.fromJson<List<ResourceResponseDto>>(
                    gson.toJson(validResources),
                    object : TypeToken<List<@JvmSuppressWildcards ResourceResponseDto>>() {}.type,
                )
            }

        assertThat(results).hasSize(validMetadata.size)
        assertThat(results.flatten().map { it.id }).isEqualTo(List(validMetadata.size) { validResources[0].id })
    }

    @Suppress("LongParameterList")
    private fun passkeyMetadata(
        name: String? = "\"example.com\"",
        username: String? = "\"ada@example.com\"",
        uris: String? = """["https://example.com"]""",
        rpId: String? = "\"example.com\"",
        credentialId: String? = "\"Y3JlZGVudGlhbC1pZC0wMQ\"",
        userHandle: String? = "\"dXNlci1oYW5kbGU\"",
        objectType: String? = null,
        prfSupport: String? = "true",
        passkey: String? = passkeyMembers(rpId, credentialId, userHandle, prfSupport),
    ): String =
        listOfNotNull(
            objectType?.let { """"object_type": $it""" },
            name?.let { """"name": $it""" },
            username?.let { """"username": $it""" },
            uris?.let { """"uris": $it""" },
            passkey?.let { """"passkey": $it""" },
        ).joinToString(", ", "{", "}")

    private fun passkeyMembers(
        rpId: String?,
        credentialId: String?,
        userHandle: String?,
        prfSupport: String?,
    ): String =
        listOfNotNull(
            rpId?.let { """"rp_id": $it""" },
            credentialId?.let { """"credential_id": $it""" },
            userHandle?.let { """"user_handle": $it""" },
            prfSupport?.let { """"prf_support": $it""" },
        ).joinToString(", ", "{", "}")

    private companion object {
        private val testedResourceTypeUuid = UUID.randomUUID()

        const val PASSWORD_AND_DESCRIPTION_NAME_MIN_LENGTH = 0
        const val PASSWORD_AND_DESCRIPTION_NAME_MAX_LENGTH = 255
        const val PASSWORD_AND_DESCRIPTION_USERNAME_MIN_LENGTH = 0
        const val PASSWORD_AND_DESCRIPTION_USERNAME_MAX_LENGTH = 255
        const val PASSWORD_AND_DESCRIPTION_URI_MIN_LENGTH = 0
        const val PASSWORD_AND_DESCRIPTION_URI_MAX_LENGTH = 1024

        const val PASSWORD_DESCRIPTION_TOTP_NAME_MIN_LENGTH = 0
        const val PASSWORD_DESCRIPTION_TOTP_NAME_MAX_LENGTH = 255
        const val PASSWORD_DESCRIPTION_TOTP_USERNAME_MIN_LENGTH = 0
        const val PASSWORD_DESCRIPTION_TOTP_USERNAME_MAX_LENGTH = 255
        const val PASSWORD_DESCRIPTION_TOTP_URI_MIN_LENGTH = 0
        const val PASSWORD_DESCRIPTION_TOTP_URI_MAX_LENGTH = 1024

        const val PASSWORD_STRING_NAME_MIN_LENGTH = 0
        const val PASSWORD_STRING_NAME_MAX_LENGTH = 255
        const val PASSWORD_STRING_USERNAME_MIN_LENGTH = 0
        const val PASSWORD_STRING_USERNAME_MAX_LENGTH = 255
        const val PASSWORD_STRING_URI_MIN_LENGTH = 0
        const val PASSWORD_STRING_URI_MAX_LENGTH = 1024
        const val PASSWORD_STRING_DESCRIPTION_MIN_LENGTH = 0
        const val PASSWORD_STRING_DESCRIPTION_MAX_LENGTH = 10_000

        const val TOTP_NAME_MIN_LENGTH = 0
        const val TOTP_NAME_MAX_LENGTH = 255
        const val TOTP_URI_MIN_LENGTH = 0
        const val TOTP_URI_MAX_LENGTH = 1024

        const val V5_CUSTOM_FIELDS_NAME_MIN_LENGTH = 0
        const val V5_CUSTOM_FIELDS_NAME_MAX_LENGTH = 255
        const val V5_CUSTOM_FIELDS_URI_MIN_LENGTH = 0
        const val V5_CUSTOM_FIELDS_URI_MAX_LENGTH = 1024
        const val V5_CUSTOM_FIELDS_DESCRIPTION_MIN_LENGTH = 0
        const val V5_CUSTOM_FIELDS_DESCRIPTION_MAX_LENGTH = 10_000

        const val V5_PASSKEY_URI_MAX_LENGTH = 1024
        const val V5_PASSKEY_URIS_MAX_ITEMS = 32
        const val V5_PASSKEY_RP_ID_MAX_LENGTH = 253
        const val V5_PASSKEY_RP_ID_LABEL_MAX_LENGTH = 63
        const val V5_PASSKEY_USER_HANDLE_MIN_LENGTH = 2
        const val V5_PASSKEY_USER_HANDLE_MAX_LENGTH = 86
        const val V5_PASSKEY_USER_HANDLE_UNDECODABLE_LENGTH = 5
        const val V5_PASSKEY_CREDENTIAL_ID_MIN_LENGTH = 22
        const val V5_PASSKEY_CREDENTIAL_ID_MAX_LENGTH = 1364
        const val V5_PASSKEY_CREDENTIAL_ID_UNDECODABLE_LENGTH = 25
    }
}
