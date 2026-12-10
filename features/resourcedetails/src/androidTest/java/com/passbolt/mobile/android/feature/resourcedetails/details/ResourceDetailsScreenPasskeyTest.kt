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

package com.passbolt.mobile.android.feature.resourcedetails.details

import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.passbolt.mobile.android.core.compose.PassboltTheme
import com.passbolt.mobile.android.jsonmodel.jsonModelModule
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import org.json.JSONArray
import org.json.JSONObject
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.koin.core.logger.Level
import org.koin.test.KoinTest
import org.koin.test.KoinTestRule
import java.time.ZonedDateTime
import com.passbolt.mobile.android.core.localization.R as LocalizationR

@RunWith(AndroidJUnit4::class)
class ResourceDetailsScreenPasskeyTest : KoinTest {
    @get:Rule(order = 0)
    val koinTestRule =
        KoinTestRule.create {
            printLogger(Level.ERROR)
            modules(jsonModelModule)
        }

    @get:Rule(order = 1)
    val composeTestRule = createComposeRule()

    @Test
    fun passkeyDetailsShowRelyingPartyUsernameAndLastModified() {
        showDetails(passkeyResource(username = USERNAME))

        composeTestRule.apply {
            onNodeWithText(getString(LocalizationR.string.resource_details_passkey_header)).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.resource_details_passkey_relying_party)).assertIsDisplayed()
            onNodeWithText(RELYING_PARTY_ID).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.resource_details_username_header)).assertIsDisplayed()
            onNodeWithText(USERNAME).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.resource_details_passkey_modified)).assertIsDisplayed()
        }
    }

    @Test
    fun passkeyDetailsReadTheRelyingPartyFromItsOwnFieldNotFromTheUri() {
        showDetails(passkeyResource(username = USERNAME, uri = "https://login.passbolt.local"))

        composeTestRule.apply {
            onNodeWithText(RELYING_PARTY_ID).assertIsDisplayed()
            onNodeWithText("login.passbolt.local").assertDoesNotExist()
        }
    }

    @Test
    fun passkeyDetailsShowNoDisplayName() {
        showDetails(passkeyResource(username = USERNAME, displayNameLeftInMetadata = DISPLAY_NAME))

        composeTestRule.onNodeWithText(DISPLAY_NAME).assertDoesNotExist()
    }

    @Test
    fun passkeyDetailsShowTheMainUri() {
        showDetails(passkeyResource(username = USERNAME))

        composeTestRule.apply {
            onNodeWithText(getString(LocalizationR.string.resource_details_url_header)).assertIsDisplayed()
            onNodeWithText(MAIN_URI).assertIsDisplayed()
        }
    }

    @Test
    fun passkeyDetailsShowNoPasswordSection() {
        showDetails(passkeyResource(username = USERNAME))

        composeTestRule.apply {
            onNodeWithText(getString(LocalizationR.string.resource_details_password_header)).assertDoesNotExist()
            onNodeWithText(getString(LocalizationR.string.resource_details_url_header)).assertDoesNotExist()
            onNodeWithText(getString(LocalizationR.string.hidden_secret)).assertDoesNotExist()
        }
    }

    @Test
    fun passkeyWithAnEmptyUsernameShowsThePlaceholder() {
        showDetails(passkeyResource(username = ""))

        composeTestRule.onNodeWithText(getString(LocalizationR.string.no_username)).assertIsDisplayed()
    }

    @Test
    fun passkeyWithoutMainUriHidesTheMainUriRow() {
        showDetails(
            resource = passkeyResource(username = USERNAME, uri = null),
            mainUri = "",
        )

        composeTestRule
            .onNodeWithText(getString(LocalizationR.string.resource_details_url_header))
            .assertDoesNotExist()
    }

    @Test
    fun deletingAPasskeyWarnsAboutTheRelyingPartyAndTheDataThatMayBeLost() {
        show(detailsState(passkeyResource(username = USERNAME)).copy(showDeleteResourceConfirmationDialog = true))

        composeTestRule
            .onNodeWithText(getString(LocalizationR.string.passkey_will_be_deleted, RELYING_PARTY_ID))
            .assertIsDisplayed()
    }

    @Test
    fun deletingAPasswordShowsTheGenericWarning() {
        show(detailsState(passwordResource()).copy(showDeleteResourceConfirmationDialog = true))

        composeTestRule.apply {
            onNodeWithText(getString(LocalizationR.string.resource_will_be_deleted)).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.passkey_will_be_deleted, RELYING_PARTY_ID)).assertDoesNotExist()
        }
    }

    private fun showDetails(
        resource: ResourceUiModel,
        mainUri: String = MAIN_URI,
    ) {
        show(
            ResourceDetailsState(
                resourceData = ResourceData(resourceModel = resource),
                metadataData = MetadataData(mainUri = mainUri),
            ),
        )
    }

    private fun show(state: ResourceDetailsState) {
        composeTestRule.setContent {
            PassboltTheme {
                ResourceDetailsScreen(
                    state = state,
                    onIntent = {},
                    snackbarHostState = SnackbarHostState(),
                    resourceIcon = null,
                )
            }
        }
    }

    private fun detailsState(resource: ResourceUiModel) =
        ResourceDetailsState(
            resourceData = ResourceData(resourceModel = resource),
            metadataData = MetadataData(mainUri = MAIN_URI),
        )

    private fun passkeyResource(
        username: String,
        uri: String? = MAIN_URI,
        displayNameLeftInMetadata: String? = null,
    ) = ResourceUiModel(
        resourceId = "resourceId",
        resourceTypeId = "resourceTypeId",
        slug = "v5-passkey",
        folderId = null,
        permission = ResourcePermission.OWNER,
        favouriteId = null,
        modified = ZonedDateTime.now().minusDays(2),
        expiry = null,
        metadataJsonModel =
            MetadataJsonModel(
                JSONObject()
                    .put("name", NAME)
                    .put("username", username)
                    .putOpt("uris", uri?.let { JSONArray(listOf(it)) })
                    .put(
                        "passkey",
                        JSONObject()
                            .put("rp_id", RELYING_PARTY_ID)
                            .put("credential_id", "Y3JlZGVudGlhbC1pZC0wMQ")
                            .put("user_handle", "dXNlci1oYW5kbGU")
                            .put("prf_support", true),
                    ).putOpt("user_display_name", displayNameLeftInMetadata)
                    .toString(),
            ),
        metadataKeyId = null,
        metadataKeyType = null,
    )

    private fun passwordResource() =
        ResourceUiModel(
            resourceId = "resourceId",
            resourceTypeId = "resourceTypeId",
            slug = "v5-default",
            folderId = null,
            permission = ResourcePermission.OWNER,
            favouriteId = null,
            modified = ZonedDateTime.now().minusDays(2),
            expiry = null,
            metadataJsonModel =
                MetadataJsonModel(
                    JSONObject()
                        .put("name", NAME)
                        .put("username", USERNAME)
                        .put("uris", JSONArray(listOf(MAIN_URI)))
                        .toString(),
                ),
            metadataKeyId = null,
            metadataKeyType = null,
        )

    private fun getString(
        @StringRes resId: Int,
        vararg formatArgs: Any,
    ) = InstrumentationRegistry.getInstrumentation().targetContext.getString(resId, *formatArgs)

    private companion object {
        private const val NAME = "Passbolt Local"
        private const val RELYING_PARTY_ID = "passbolt.local"
        private const val MAIN_URI = "https://passbolt.local"
        private const val USERNAME = "john@passbolt.com"
        private const val DISPLAY_NAME = "John Doe"
    }
}
