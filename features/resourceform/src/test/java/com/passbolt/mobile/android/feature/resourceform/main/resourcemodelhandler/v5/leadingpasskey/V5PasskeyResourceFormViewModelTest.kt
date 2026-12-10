package com.passbolt.mobile.android.feature.resourceform.main.resourcemodelhandler.v5.leadingpasskey

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.domain.metadata.usecase.GetMetadataTypesSettingsUseCase
import com.passbolt.mobile.android.domain.resources.actions.ResourceUpdateActionResult
import com.passbolt.mobile.android.domain.resources.actions.ResourceUpdateActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult
import com.passbolt.mobile.android.domain.resources.usecase.GetDefaultCreateContentTypeUseCase
import com.passbolt.mobile.android.domain.resources.usecase.GetEditContentTypeUseCase
import com.passbolt.mobile.android.domain.resources.usecase.db.GetLocalResourceUseCase
import com.passbolt.mobile.android.domain.secrets.model.SecretJsonModel
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetSessionExpiryUseCase
import com.passbolt.mobile.android.feature.resourceform.main.DEFAULT_METADATA_TYPES_SETTINGS
import com.passbolt.mobile.android.feature.resourceform.main.PasskeyData
import com.passbolt.mobile.android.feature.resourceform.main.PasswordData
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.AdditionalUrisResult
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.AppearanceResult
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.DescriptionResult
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.ExpandAdvancedSettings
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.NameTextChanged
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormIntent.UpdateResource
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormSideEffect.NavigateBack
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormSideEffect.NavigateBackWithEditSuccess
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormSideEffect.ShowToast
import com.passbolt.mobile.android.feature.resourceform.main.ResourceFormViewModel
import com.passbolt.mobile.android.feature.resourceform.main.ResourceModelHandler
import com.passbolt.mobile.android.feature.resourceform.main.ToastMessage
import com.passbolt.mobile.android.feature.resourceform.main.mockGetDefaultCreateContentTypeUseCase
import com.passbolt.mobile.android.feature.resourceform.main.mockGetEditContentTypeUseCase
import com.passbolt.mobile.android.feature.resourceform.main.mockGetLocalResourceUseCase
import com.passbolt.mobile.android.feature.resourceform.main.mockGetMetadataTypesSettingsUseCase
import com.passbolt.mobile.android.feature.resourceform.main.mockResourceUpdateActionsInteractorFactory
import com.passbolt.mobile.android.feature.resourceform.main.mockSecretPropertiesActionsInteractorSecretPropertiesActionsInteractorFactory
import com.passbolt.mobile.android.feature.resourceform.main.testResourceFormModule
import com.passbolt.mobile.android.supportedresourceTypes.ContentType
import com.passbolt.mobile.android.ui.AdditionalUrisUiModel
import com.passbolt.mobile.android.ui.LeadingContentType
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.MetadataKeyTypeModel
import com.passbolt.mobile.android.ui.MetadataTypeModel
import com.passbolt.mobile.android.ui.ResourceAppearanceModel
import com.passbolt.mobile.android.ui.ResourceAppearanceModel.Companion.ICON_TYPE_KEEPASS
import com.passbolt.mobile.android.ui.ResourceFormMode
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Metadata.APPEARANCE
import com.passbolt.mobile.android.ui.ResourceFormUiModel.Metadata.DESCRIPTION
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.parameter.parametersOf
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.koin.test.inject
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.eq
import org.mockito.kotlin.mock
import org.mockito.kotlin.reset
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import org.skyscreamer.jsonassert.JSONAssert
import java.time.ZonedDateTime
import kotlin.test.assertIs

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

@OptIn(ExperimentalCoroutinesApi::class)
class V5PasskeyResourceFormViewModelTest : KoinTest {
    private val resourceModelHandler: ResourceModelHandler by inject()
    private val mockResourceUpdateActionsInteractor = mock<ResourceUpdateActionsInteractor>()

    private val testDispatcher = StandardTestDispatcher()

    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(testResourceFormModule)
        }

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)
        stubPasskeyEditMode()

        val passphraseMemoryCache: PassphraseMemoryCache = get()
        whenever(passphraseMemoryCache.getSessionDurationSeconds()) doReturn 5 * 60

        val getSessionExpiryUseCase: GetSessionExpiryUseCase = get()
        whenever(getSessionExpiryUseCase.execute(Unit)) doReturn
            GetSessionExpiryUseCase.Output.JwtWillExpire(ZonedDateTime.now().plusMinutes(5))
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
        reset(
            mockGetDefaultCreateContentTypeUseCase,
            mockGetEditContentTypeUseCase,
            mockGetLocalResourceUseCase,
            mockGetMetadataTypesSettingsUseCase,
            mockResourceUpdateActionsInteractorFactory,
            mockSecretPropertiesActionsInteractorSecretPropertiesActionsInteractorFactory,
        )
    }

    @Test
    fun `passkey edit mode shows the name and the read-only passkey values`() =
        runTest {
            val viewModel = editModeViewModel()

            assertThat(resourceModelHandler.contentType).isEqualTo(ContentType.V5Passkey)
            assertThat(resourceModelHandler.metadataType).isEqualTo(MetadataTypeModel.V5)
            val state = viewModel.viewState.value
            assertThat(state.leadingContentType).isEqualTo(LeadingContentType.PASSKEY)
            assertThat(state.name).isEqualTo(PASSKEY_NAME)
            assertThat(state.passkeyData)
                .isEqualTo(
                    PasskeyData(
                        relyingPartyId = "example.com",
                        username = "ada@example.com",
                        website = "https://example.com",
                        displayName = "Ada Lovelace",
                    ),
                )
            assertThat(state.passwordData).isEqualTo(PasswordData())
            assertThat(state.isPrimaryButtonVisible).isTrue()
            assertThat(state.showUpgradePanel).isFalse()
        }

    @Test
    fun `advanced settings offer description and appearance only`() =
        runTest {
            val viewModel = editModeViewModel()

            viewModel.onIntent(ExpandAdvancedSettings)

            val state = viewModel.viewState.value
            assertThat(state.supportedMetadata).containsExactly(DESCRIPTION, APPEARANCE).inOrder()
            assertThat(state.supportedAdditionalSecrets).isEmpty()
        }

    @Test
    fun `name change keeps every passkey property`() =
        runTest {
            val viewModel = editModeViewModel()

            viewModel.onIntent(NameTextChanged(NEW_NAME))

            assertThat(resourceModelHandler.contentType).isEqualTo(ContentType.V5Passkey)
            assertThat(viewModel.viewState.value.name).isEqualTo(NEW_NAME)
            JSONAssert.assertEquals(
                passkeyMetadataJson(name = NEW_NAME),
                resourceModelHandler.resourceMetadata.json,
                STRICT_MODE_ENABLED,
            )
        }

    @Test
    fun `description result keeps every passkey property`() =
        runTest {
            val viewModel = editModeViewModel()

            viewModel.onIntent(DescriptionResult(DESCRIPTION_TEXT))

            assertThat(resourceModelHandler.contentType).isEqualTo(ContentType.V5Passkey)
            JSONAssert.assertEquals(
                passkeyMetadataJson(description = DESCRIPTION_TEXT),
                resourceModelHandler.resourceMetadata.json,
                STRICT_MODE_ENABLED,
            )
        }

    @Test
    fun `appearance result keeps every passkey property`() =
        runTest {
            val viewModel = editModeViewModel()

            viewModel.onIntent(AppearanceResult(KEEPASS_APPEARANCE))

            assertThat(resourceModelHandler.contentType).isEqualTo(ContentType.V5Passkey)
            JSONAssert.assertEquals(
                passkeyMetadataJson(icon = KEEPASS_ICON_JSON),
                resourceModelHandler.resourceMetadata.json,
                STRICT_MODE_ENABLED,
            )
        }

    @Test
    fun `additional uris result is not applied to a passkey`() =
        runTest {
            val viewModel = editModeViewModel()

            viewModel.onIntent(
                AdditionalUrisResult(
                    AdditionalUrisUiModel(
                        mainUri = "https://attacker.example",
                        additionalUris = listOf("https://other.example"),
                    ),
                ),
            )

            assertThat(resourceModelHandler.contentType).isEqualTo(ContentType.V5Passkey)
            JSONAssert.assertEquals(
                passkeyMetadataJson(),
                resourceModelHandler.resourceMetadata.json,
                STRICT_MODE_ENABLED,
            )
        }

    @Test
    fun `editing name description and icon leaves the secret untouched`() =
        runTest {
            val viewModel = editModeViewModel()

            viewModel.onIntent(NameTextChanged(NEW_NAME))
            viewModel.onIntent(DescriptionResult(DESCRIPTION_TEXT))
            viewModel.onIntent(AppearanceResult(KEEPASS_APPEARANCE))

            assertThat(resourceModelHandler.resourceSecret.json).isEqualTo(PASSKEY_SECRET_JSON)
            assertThat(resourceModelHandler.getResourceSecretWithRequiredFields().json)
                .isEqualTo(PASSKEY_SECRET_JSON)
            assertThat(resourceModelHandler.isSecretModified()).isFalse()
        }

    @Test
    fun `update rebuilds the passkey secret exactly as read`() =
        runTest {
            var rebuiltSecret: SecretJsonModel? = null
            var updatedMetadata: MetadataJsonModel? = null
            mockResourceUpdateActionsInteractor.stub {
                on { updateGenericResource(any(), any(), any(), any(), any()) }.thenAnswer { invocation ->
                    updatedMetadata =
                        invocation
                            .getArgument<(MetadataJsonModel) -> MetadataJsonModel>(1)
                            .invoke(MetadataJsonModel(passkeyMetadataJson()))
                    rebuiltSecret =
                        invocation
                            .getArgument<(SecretJsonModel) -> SecretJsonModel>(2)
                            .invoke(SecretJsonModel(PASSKEY_SECRET_JSON))
                    flowOf(ResourceUpdateActionResult.Success(RESOURCE_ID, NEW_NAME))
                }
            }
            val viewModel = editModeViewModel()
            viewModel.onIntent(NameTextChanged(NEW_NAME))

            viewModel.sideEffect.test {
                viewModel.onIntent(UpdateResource)
                advanceUntilIdle()

                val sideEffect = awaitItem()
                assertIs<NavigateBackWithEditSuccess>(sideEffect)
                assertThat(sideEffect.name).isEqualTo(NEW_NAME)
            }
            verify(mockResourceUpdateActionsInteractor)
                .updateGenericResource(eq(ContentType.V5Passkey), any(), any(), any(), any())
            assertThat(requireNotNull(rebuiltSecret).json).isEqualTo(PASSKEY_SECRET_JSON)
            JSONAssert.assertEquals(
                passkeyMetadataJson(name = NEW_NAME),
                requireNotNull(updatedMetadata).json,
                STRICT_MODE_ENABLED,
            )
        }

    @Test
    fun `create mode never initialises a passkey model even when the content type is offered`() =
        runTest {
            mockGetDefaultCreateContentTypeUseCase.stub {
                on { execute(any()) }.thenReturn(
                    GetDefaultCreateContentTypeUseCase.Output.CreationContentType(
                        metadataType = MetadataTypeModel.V5,
                        contentType = ContentType.V5Passkey,
                    ),
                )
            }
            val viewModel: ResourceFormViewModel = get { parametersOf(CREATE_PASSKEY_MODE) }

            viewModel.sideEffect.test {
                advanceUntilIdle()

                val toast = awaitItem()
                assertIs<ShowToast>(toast)
                assertThat(toast.type).isEqualTo(ToastMessage.CREATE_INITIALIZATION_ERROR)
                assertIs<NavigateBack>(awaitItem())
            }
        }

    private fun editModeViewModel(): ResourceFormViewModel {
        val viewModel: ResourceFormViewModel = get { parametersOf(EDIT_MODE) }
        testDispatcher.scheduler.advanceUntilIdle()
        return viewModel
    }

    private fun stubPasskeyEditMode() {
        mockGetMetadataTypesSettingsUseCase.stub {
            on { execute(Unit) }.thenReturn(GetMetadataTypesSettingsUseCase.Output(DEFAULT_METADATA_TYPES_SETTINGS))
        }
        mockGetLocalResourceUseCase.stub {
            on { execute(any()) }.thenAnswer { GetLocalResourceUseCase.Output(passkeyResource()) }
        }
        mockGetEditContentTypeUseCase.stub {
            on { execute(any()) }.thenReturn(
                GetEditContentTypeUseCase.Output(
                    contentType = ContentType.V5Passkey,
                    metadataType = MetadataTypeModel.V5,
                ),
            )
        }
        val secretInteractorMock = mock<SecretPropertiesActionsInteractor>()
        secretInteractorMock.stub {
            on { provideDecryptedSecret() }.thenAnswer {
                flowOf(
                    SecretPropertyActionResult.Success(
                        label = "secret",
                        isSecret = true,
                        result = SecretJsonModel(PASSKEY_SECRET_JSON),
                    ),
                )
            }
        }
        mockSecretPropertiesActionsInteractorSecretPropertiesActionsInteractorFactory.stub {
            on { create(any()) }.thenReturn(secretInteractorMock)
        }
        mockResourceUpdateActionsInteractorFactory.stub {
            on { create(any()) }.thenReturn(mockResourceUpdateActionsInteractor)
        }
    }

    private fun passkeyResource() =
        ResourceUiModel(
            resourceId = RESOURCE_ID,
            resourceTypeId = "resourceTypeId",
            slug = ContentType.V5Passkey.slug,
            folderId = null,
            permission = ResourcePermission.OWNER,
            favouriteId = null,
            modified = ZonedDateTime.now(),
            expiry = null,
            metadataKeyId = "metadataKeyId",
            metadataKeyType = MetadataKeyTypeModel.SHARED,
            metadataJsonModel = MetadataJsonModel(passkeyMetadataJson()),
        )

    private fun passkeyMetadataJson(
        name: String = PASSKEY_NAME,
        description: String? = null,
        icon: String? = null,
    ): String =
        """
        {
            "object_type": "PASSBOLT_RESOURCE_METADATA",
            "name": "$name",
            "username": "ada@example.com",
            "uris": ["https://example.com"],
            "passkey": {
                "rp_id": "example.com",
                "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ",
                "user_handle": "dXNlci1oYW5kbGU",
                "prf_support": true
            }
            ${description?.let { """, "description": "$it"""" }.orEmpty()}
            ${icon?.let { """, "icon": $it""" }.orEmpty()}
        }
        """.trimIndent()

    private companion object {
        private const val STRICT_MODE_ENABLED = true
        private const val RESOURCE_ID = "resourceId"
        private const val PASSKEY_NAME = "Example"
        private const val NEW_NAME = "Example work account"
        private const val DESCRIPTION_TEXT = "Registered from the work laptop"
        private const val KEEPASS_ICON_JSON =
            """{"type": "keepass-icon-set", "value": 7, "background_color": "#FF0000"}"""

        private val KEEPASS_APPEARANCE =
            ResourceAppearanceModel(iconType = ICON_TYPE_KEEPASS, iconBackgroundHexColor = "#FF0000", iconValue = 7)

        private val PASSKEY_SECRET_JSON =
            """
            {
                "object_type": "PASSBOLT_SECRET_DATA",
                "resource_type_slug": "v5-passkey",
                "username": "ada@example.com",
                "passkey": {
                    "rp_id": "example.com",
                    "credential_id": "Y3JlZGVudGlhbC1pZC0wMQ",
                    "algorithm": -7,
                    "private_key": "MEECAQAwEwYHKoZIzj0CAQYIKoZIzj0DAQcEJzAlAgEBBCCv-QfJn5rTqubEzfIRIrzivWi1KD5pBxVK2RGED6IIzw",
                    "user_display_name": "Ada Lovelace",
                    "hmac_credentials": {
                        "algorithm": "hmac-sha256",
                        "cred_with_uv": "AAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAAA",
                        "cred_without_uv": "BBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBBB"
                    }
                }
            }
            """.trimIndent()

        private val EDIT_MODE = ResourceFormMode.Edit(resourceId = RESOURCE_ID, resourceName = PASSKEY_NAME)

        private val CREATE_PASSKEY_MODE =
            ResourceFormMode.Create(
                leadingContentType = LeadingContentType.PASSKEY,
                parentFolderId = null,
            )
    }
}
