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

package com.passbolt.mobile.android.feature.home.screen

import app.cash.turbine.test
import com.google.common.truth.Truth.assertThat
import com.google.gson.GsonBuilder
import com.jayway.jsonpath.Configuration
import com.jayway.jsonpath.Option
import com.jayway.jsonpath.spi.json.GsonJsonProvider
import com.jayway.jsonpath.spi.mapper.GsonMappingProvider
import com.passbolt.mobile.android.common.autofill.DetectAutofillConflict
import com.passbolt.mobile.android.common.datarefresh.DataRefreshTrackingFlow
import com.passbolt.mobile.android.commontest.TestCoroutineLaunchContext
import com.passbolt.mobile.android.commontest.session.validSessionTestModule
import com.passbolt.mobile.android.core.idlingresource.SearchIdlingResource
import com.passbolt.mobile.android.core.mvp.authentication.SessionRefreshTrackingFlow
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountDataUseCase
import com.passbolt.mobile.android.domain.folders.usecase.GetLocalFolderDetailsUseCase
import com.passbolt.mobile.android.domain.metadata.interactor.ResourceAccessInteractor
import com.passbolt.mobile.android.domain.preferences.usecase.GetHomeDisplayViewPreferencesUseCase
import com.passbolt.mobile.android.domain.resources.actions.ResourceCommonActionResult
import com.passbolt.mobile.android.domain.resources.actions.ResourceCommonActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.ResourcePropertiesActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.ResourcePropertyActionResult
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractor
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertyActionResult
import com.passbolt.mobile.android.domain.users.profile.UserProfileInteractor
import com.passbolt.mobile.android.domain.users.profile.UserProfileRefreshTrackingFlow
import com.passbolt.mobile.android.feature.home.screen.HomeIntent.CopyNote
import com.passbolt.mobile.android.feature.home.screen.HomeIntent.CopyPassword
import com.passbolt.mobile.android.feature.home.screen.HomeIntent.CopyResourceMetadataDescription
import com.passbolt.mobile.android.feature.home.screen.HomeIntent.CopyResourceUri
import com.passbolt.mobile.android.feature.home.screen.HomeIntent.CopyResourceUsername
import com.passbolt.mobile.android.feature.home.screen.HomeIntent.Initialize
import com.passbolt.mobile.android.feature.home.screen.HomeIntent.LaunchResourceWebsite
import com.passbolt.mobile.android.feature.home.screen.HomeIntent.OpenResourceMenu
import com.passbolt.mobile.android.feature.home.screen.HomeIntent.ToggleResourceFavourite
import com.passbolt.mobile.android.feature.home.screen.HomeSideEffect.CopyToClipboard
import com.passbolt.mobile.android.feature.home.screen.HomeSideEffect.NavigateToResourceUri
import com.passbolt.mobile.android.feature.home.screen.HomeSideEffect.ShowErrorSnackbar
import com.passbolt.mobile.android.feature.home.screen.ShowSuggestedModel.DoNotShow
import com.passbolt.mobile.android.feature.home.screen.SnackbarErrorType.DECRYPTION_FAILURE
import com.passbolt.mobile.android.feature.home.screen.SnackbarErrorType.TOGGLE_FAVOURITE_FAILURE
import com.passbolt.mobile.android.feature.home.screen.data.HomeData
import com.passbolt.mobile.android.feature.home.screen.data.HomeDataProvider
import com.passbolt.mobile.android.jsonmodel.JSON_MODEL_GSON
import com.passbolt.mobile.android.jsonmodel.jsonpathops.JsonPathJsonPathOps
import com.passbolt.mobile.android.jsonmodel.jsonpathops.JsonPathsOps
import com.passbolt.mobile.android.ui.DefaultFilterUiModel
import com.passbolt.mobile.android.ui.HomeDisplayViewModel.NotLoaded
import com.passbolt.mobile.android.ui.HomeDisplayViewPreferencesUiModel
import com.passbolt.mobile.android.ui.HomeDisplayViewUiModel
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourceMoreMenuModel.FavouriteOption.ADD_TO_FAVOURITES
import com.passbolt.mobile.android.ui.ResourceMoreMenuModel.FavouriteOption.REMOVE_FROM_FAVOURITES
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import org.koin.core.logger.Level
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.qualifier.named
import org.koin.dsl.bind
import org.koin.dsl.module
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import org.koin.test.get
import org.koin.test.mock.declare
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.verify
import org.mockito.kotlin.whenever
import java.time.ZonedDateTime
import java.util.EnumSet
import kotlin.test.assertIs
import kotlin.time.ExperimentalTime

@OptIn(ExperimentalCoroutinesApi::class, ExperimentalTime::class)
class HomeViewModelMenuTest : KoinTest {
    @get:Rule
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(
                module {
                    singleOf(::TestCoroutineLaunchContext) bind CoroutineLaunchContext::class
                    singleOf(::DataRefreshTrackingFlow)
                    singleOf(::SessionRefreshTrackingFlow)
                    single { mock<GetSelectedAccountDataUseCase>() }
                    single { mock<GetHomeDisplayViewPreferencesUseCase>() }
                    single { mock<HomeDataProvider>() }
                    single { mock<GetLocalFolderDetailsUseCase>() }
                    single { mock<ResourceAccessInteractor>() }
                    single { mock<DetectAutofillConflict>() }
                    single {
                        mock<UserProfileInteractor> {
                            on { fetchAndUpdateUserProfile() } doReturn UserProfileInteractor.Output.Success
                        }
                    }
                    singleOf(::UserProfileRefreshTrackingFlow)
                    singleOf(::SearchIdlingResource)
                    single(named(JSON_MODEL_GSON)) { GsonBuilder().serializeNulls().create() }
                    single {
                        Configuration
                            .builder()
                            .jsonProvider(GsonJsonProvider())
                            .mappingProvider(GsonMappingProvider())
                            .options(EnumSet.noneOf(Option::class.java))
                            .build()
                    }
                    singleOf(::JsonPathJsonPathOps) bind JsonPathsOps::class
                    factoryOf(::HomeViewModel)
                },
                validSessionTestModule,
            )
        }

    private val testDispatcher = StandardTestDispatcher()
    private lateinit var viewModel: HomeViewModel

    @Before
    fun setUp() {
        Dispatchers.setMain(testDispatcher)

        whenever(get<GetSelectedAccountDataUseCase>().execute(anyOrNull())).thenReturn(
            GetSelectedAccountDataUseCase.Output(
                firstName = "First",
                lastName = "Last",
                email = "first@passbolt.com",
                avatarUrl = "www.passbolt.com/avatar.png",
                url = "www.passbolt.com",
                serverId = "1",
                label = "label",
                role = "user",
            ),
        )

        whenever(get<GetHomeDisplayViewPreferencesUseCase>().execute(Unit)).thenReturn(
            HomeDisplayViewPreferencesUiModel(
                lastUsedHomeView = HomeDisplayViewUiModel.ALL_ITEMS,
                userSetHomeView = DefaultFilterUiModel.ALL_ITEMS,
            ),
        )

        get<HomeDataProvider>().stub {
            on {
                provideData(
                    any(),
                    any(),
                    any(),
                    any(),
                )
            }.doReturn(HomeData())
        }

        get<ResourceAccessInteractor>().stub {
            on { canCreateResource(anyOrNull()) }.doReturn(true)
            on { canShareResource() }.doReturn(true)
        }
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `should show resource more menu when opening resource menu`() =
        runTest {
            viewModel = get()
            val resource = mockResourceModel("Test Resource")

            viewModel.viewState.test {
                skipItems(1)

                viewModel.onIntent(OpenResourceMenu(resource))

                val state = awaitItem()
                assertThat(state.showResourceMoreBottomSheet).isTrue()
                assertThat(state.moreMenuResource).isEqualTo(resource)
            }
        }

    @Test
    fun `should copy username to clipboard`() =
        runTest {
            val resourcePropertiesInteractor = mock<ResourcePropertiesActionsInteractor>()
            whenever(resourcePropertiesInteractor.provideUsername()).thenReturn(
                flowOf(
                    ResourcePropertyActionResult(
                        label = "Username",
                        result = "testuser",
                        isSecret = false,
                    ),
                ),
            )
            declare { resourcePropertiesInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Resource 1")))

            viewModel.sideEffect.test {
                viewModel.onIntent(CopyResourceUsername)

                val effect = awaitItem()
                assertIs<CopyToClipboard>(effect)
                assertThat(effect.label).isEqualTo("Username")
                assertThat(effect.value).isEqualTo("testuser")
                assertThat(effect.isSensitive).isFalse()
            }
        }

    @Test
    fun `should copy metadata description to clipboard`() =
        runTest {
            val resourcePropertiesInteractor = mock<ResourcePropertiesActionsInteractor>()
            whenever(resourcePropertiesInteractor.provideMetadataDescription()).thenReturn(
                flowOf(
                    ResourcePropertyActionResult(
                        label = "Description",
                        result = "description text",
                        isSecret = false,
                    ),
                ),
            )
            declare { resourcePropertiesInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Resource 1")))

            viewModel.sideEffect.test {
                viewModel.onIntent(CopyResourceMetadataDescription)

                val effect = awaitItem()
                assertIs<CopyToClipboard>(effect)
                assertThat(effect.label).isEqualTo("Description")
                assertThat(effect.value).isEqualTo("description text")
                assertThat(effect.isSensitive).isFalse()
            }
        }

    @Test
    fun `should copy resource uri to clipboard`() =
        runTest {
            val resourcePropertiesInteractor = mock<ResourcePropertiesActionsInteractor>()
            whenever(resourcePropertiesInteractor.provideMainUri()).thenReturn(
                flowOf(
                    ResourcePropertyActionResult(
                        label = "Uri",
                        result = "main uri",
                        isSecret = false,
                    ),
                ),
            )
            declare { resourcePropertiesInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Resource 1")))

            viewModel.sideEffect.test {
                viewModel.onIntent(CopyResourceUri)

                val effect = awaitItem()
                assertIs<CopyToClipboard>(effect)
                assertThat(effect.label).isEqualTo("Uri")
                assertThat(effect.value).isEqualTo("main uri")
                assertThat(effect.isSensitive).isFalse()
            }
        }

    @Test
    fun `should copy password to clipboard`() =
        runTest {
            val secretPropertiesInteractor = mock<SecretPropertiesActionsInteractor>()
            whenever(secretPropertiesInteractor.providePassword()).thenReturn(
                flowOf(
                    SecretPropertyActionResult.Success(
                        label = "Password",
                        result = "password",
                        isSecret = true,
                    ),
                ),
            )
            declare { secretPropertiesInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Resource 1")))

            viewModel.sideEffect.test {
                viewModel.onIntent(CopyPassword)

                val effect = awaitItem()
                assertIs<CopyToClipboard>(effect)
                assertThat(effect.label).isEqualTo("Password")
                assertThat(effect.value).isEqualTo("password")
                assertThat(effect.isSensitive).isTrue()
            }
        }

    @Test
    fun `should copy note to clipboard`() =
        runTest {
            val secretPropertiesInteractor = mock<SecretPropertiesActionsInteractor>()
            whenever(secretPropertiesInteractor.provideNote()).thenReturn(
                flowOf(
                    SecretPropertyActionResult.Success(
                        label = "Note",
                        result = "note content",
                        isSecret = true,
                    ),
                ),
            )
            declare { secretPropertiesInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Resource 1")))

            viewModel.sideEffect.test {
                viewModel.onIntent(CopyNote)

                val effect = awaitItem()
                assertIs<CopyToClipboard>(effect)
                assertThat(effect.label).isEqualTo("Note")
                assertThat(effect.value).isEqualTo("note content")
                assertThat(effect.isSensitive).isTrue()
            }
        }

    @Test
    fun `should show error snackbar and copy nothing when password secret is refused`() =
        runTest {
            val secretPropertiesInteractor = mock<SecretPropertiesActionsInteractor>()
            whenever(secretPropertiesInteractor.providePassword()).thenReturn(
                flowOf(SecretPropertyActionResult.DecryptionFailure()),
            )
            declare { secretPropertiesInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Resource 1")))

            viewModel.sideEffect.test {
                viewModel.onIntent(CopyPassword)

                val effect = awaitItem()
                assertIs<ShowErrorSnackbar>(effect)
                assertThat(effect.type).isEqualTo(DECRYPTION_FAILURE)
                expectNoEvents()
            }
        }

    @Test
    fun `should show error snackbar and copy nothing when note secret is refused`() =
        runTest {
            val secretPropertiesInteractor = mock<SecretPropertiesActionsInteractor>()
            whenever(secretPropertiesInteractor.provideNote()).thenReturn(
                flowOf(SecretPropertyActionResult.DecryptionFailure()),
            )
            declare { secretPropertiesInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Resource 1")))

            viewModel.sideEffect.test {
                viewModel.onIntent(CopyNote)

                val effect = awaitItem()
                assertIs<ShowErrorSnackbar>(effect)
                assertThat(effect.type).isEqualTo(DECRYPTION_FAILURE)
                expectNoEvents()
            }
        }

    @Test
    fun `should launch website uri`() =
        runTest {
            val resourcePropertiesInteractor = mock<ResourcePropertiesActionsInteractor>()
            whenever(resourcePropertiesInteractor.provideMainUri()).thenReturn(
                flowOf(
                    ResourcePropertyActionResult(
                        label = "Uri",
                        result = "main uri",
                        isSecret = false,
                    ),
                ),
            )
            declare { resourcePropertiesInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Resource 1")))

            viewModel.sideEffect.test {
                viewModel.onIntent(LaunchResourceWebsite)

                val effect = awaitItem()
                assertIs<NavigateToResourceUri>(effect)
                assertThat(effect.url).isEqualTo("main uri")
            }
        }

    @Test
    fun `should toggle resource favourite successfully when adding to favourites`() =
        runTest {
            mockResourceModel("Test Resource")
            val resourceCommonActionsInteractor = mock<ResourceCommonActionsInteractor>()
            whenever(resourceCommonActionsInteractor.toggleFavourite(ADD_TO_FAVOURITES)).thenReturn(
                flowOf(
                    ResourceCommonActionResult.Success("Test Resource"),
                ),
            )
            declare { resourceCommonActionsInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Test Resource")))
            viewModel.onIntent(ToggleResourceFavourite(ADD_TO_FAVOURITES))

            verify(resourceCommonActionsInteractor).toggleFavourite(ADD_TO_FAVOURITES)
        }

    @Test
    fun `should toggle resource favourite successfully when removing from favourites`() =
        runTest {
            mockResourceModel("Test Resource")
            val resourceCommonActionsInteractor = mock<ResourceCommonActionsInteractor>()
            whenever(resourceCommonActionsInteractor.toggleFavourite(REMOVE_FROM_FAVOURITES)).thenReturn(
                flowOf(
                    ResourceCommonActionResult.Success("Test Resource"),
                ),
            )
            declare { resourceCommonActionsInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Test Resource")))
            viewModel.onIntent(ToggleResourceFavourite(REMOVE_FROM_FAVOURITES))

            verify(resourceCommonActionsInteractor).toggleFavourite(REMOVE_FROM_FAVOURITES)
        }

    @Test
    fun `should show error snackbar when toggle favourite fails`() =
        runTest {
            mockResourceModel("Test Resource")
            val resourceCommonActionsInteractor = mock<ResourceCommonActionsInteractor>()
            whenever(resourceCommonActionsInteractor.toggleFavourite(any())).thenReturn(
                flowOf(ResourceCommonActionResult.Failure),
            )
            declare { resourceCommonActionsInteractor }

            viewModel = get()
            viewModel.onIntent(OpenResourceMenu(mockResourceModel("Test Resource")))

            viewModel.sideEffect.test {
                viewModel.onIntent(ToggleResourceFavourite(ADD_TO_FAVOURITES))

                val effect = awaitItem()
                assertIs<ShowErrorSnackbar>(effect)
                assertThat(effect.type).isEqualTo(TOGGLE_FAVOURITE_FAILURE)
            }
        }

    @Test
    fun `should detect autofill conflict when detector returns true on initialize`() =
        runTest {
            val detectAutofillConflict: DetectAutofillConflict = get()
            whenever(detectAutofillConflict.invoke()).thenReturn(true)

            viewModel = get()
            viewModel.onIntent(Initialize(DoNotShow, NotLoaded))

            viewModel.viewState.test {
                skipItems(1)

                val state = awaitItem()
                assertThat(state.isAutofillConflictDetected).isTrue()
            }
            verify(detectAutofillConflict).invoke()
        }

    @Test
    fun `should not detect autofill conflict when detector returns false on initialize`() =
        runTest {
            val detectAutofillConflict: DetectAutofillConflict = get()
            whenever(detectAutofillConflict.invoke()).thenReturn(false)

            viewModel = get()
            viewModel.onIntent(Initialize(DoNotShow, NotLoaded))

            viewModel.viewState.test {
                skipItems(1)

                val state = awaitItem()
                assertThat(state.isAutofillConflictDetected).isFalse()
            }
            verify(detectAutofillConflict).invoke()
        }

    private fun mockResourceModel(name: String) =
        ResourceUiModel(
            resourceId = "id1",
            resourceTypeId = "resTypeId",
            slug = "password-and-description",
            folderId = "folderId",
            permission = ResourcePermission.READ,
            favouriteId = null,
            modified = ZonedDateTime.now(),
            expiry = null,
            metadataJsonModel =
                MetadataJsonModel(
                    """
                    {
                        "name": "$name",
                        "uri": "https://example.com",
                        "username": "testuser",
                        "description": "Test description"
                    }
                    """.trimIndent(),
                ),
            metadataKeyId = null,
            metadataKeyType = null,
        )
}
