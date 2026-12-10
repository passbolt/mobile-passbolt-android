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

package com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill

import androidx.annotation.StringRes
import androidx.compose.material3.SnackbarHostState
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.compose.PassboltTheme
import com.passbolt.mobile.android.feature.settings.screen.appsettings.autofill.AutofillSettingsIntent.ToggleCredentialProvider
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.passbolt.mobile.android.core.localization.R as LocalizationR

@RunWith(AndroidJUnit4::class)
class AutofillSettingsScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    private val intents = mutableListOf<AutofillSettingsIntent>()

    @Test
    fun credentialProviderRowShowsItsTitleAndDescriptionWhenSupported() {
        showSettings(AutofillSettingsState(isCredentialProviderSupported = true, isCredentialProviderChecked = true))

        composeTestRule.apply {
            onNodeWithText(getString(LocalizationR.string.settings_credential_provider))
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsEnabled()
            onNodeWithText(getString(LocalizationR.string.settings_credential_provider_description)).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.settings_credential_provider_not_supported)).assertDoesNotExist()
        }
    }

    @Test
    fun tappingTheCredentialProviderRowEmitsTheToggleIntent() {
        showSettings(AutofillSettingsState(isCredentialProviderSupported = true, isCredentialProviderChecked = false))

        composeTestRule
            .onNodeWithText(getString(LocalizationR.string.settings_credential_provider))
            .performScrollTo()
            .performClick()

        assertThat(intents).containsExactly(ToggleCredentialProvider)
    }

    @Test
    fun credentialProviderRowIsGreyedWithANoteBelowAndroid14() {
        showSettings(
            AutofillSettingsState(
                isNativeAutofillChecked = true,
                isCredentialProviderSupported = false,
                isCredentialProviderChecked = false,
            ),
        )

        composeTestRule.apply {
            onNodeWithText(getString(LocalizationR.string.settings_credential_provider))
                .performScrollTo()
                .assertIsDisplayed()
                .assertIsNotEnabled()
            onNodeWithText(getString(LocalizationR.string.settings_credential_provider_not_supported)).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.settings_credential_provider_autofill_only)).assertDoesNotExist()
            onNodeWithText(getString(LocalizationR.string.settings_credential_provider)).performClick()
        }

        assertThat(intents).isEmpty()
    }

    @Test
    fun credentialProviderRowAsksToReselectWhenPassboltIsOnlyTheAutofillService() {
        showSettings(
            AutofillSettingsState(
                isNativeAutofillChecked = true,
                isCredentialProviderSupported = true,
                isCredentialProviderChecked = false,
            ),
        )

        composeTestRule
            .onNodeWithText(getString(LocalizationR.string.settings_credential_provider_autofill_only))
            .performScrollTo()
            .assertIsDisplayed()
    }

    @Test
    fun credentialProviderRowHasNoReselectNoteOncePasskeysAreOn() {
        showSettings(
            AutofillSettingsState(
                isNativeAutofillChecked = true,
                isCredentialProviderSupported = true,
                isCredentialProviderChecked = true,
            ),
        )

        composeTestRule
            .onNodeWithText(getString(LocalizationR.string.settings_credential_provider_autofill_only))
            .assertDoesNotExist()
    }

    private fun showSettings(state: AutofillSettingsState) {
        composeTestRule.setContent {
            PassboltTheme {
                AutofillSettingsScreen(
                    state = state,
                    snackbarHostState = SnackbarHostState(),
                    onIntent = { intents += it },
                )
            }
        }
    }

    private fun getString(
        @StringRes resId: Int,
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(resId)
}
