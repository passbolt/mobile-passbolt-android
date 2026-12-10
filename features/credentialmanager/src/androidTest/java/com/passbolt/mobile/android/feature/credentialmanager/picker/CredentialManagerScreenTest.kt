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

import androidx.annotation.StringRes
import androidx.compose.ui.semantics.ProgressBarRangeInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.hasProgressBarRangeInfo
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_ENTRY
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import com.passbolt.mobile.android.core.localization.R as LocalizationR

@RunWith(AndroidJUnit4::class)
class CredentialManagerScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun savingAPasskeyShowsTheProgressDialogWithItsMessage() {
        showScreen(showProgress = true, requestKind = PASSKEY_CREATION)

        composeTestRule.apply {
            onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.credential_manager_saving_passkey)).assertIsDisplayed()
        }
    }

    @Test
    fun signingInWithAPasskeyShowsTheProgressDialogWithoutAMessage() {
        showScreen(showProgress = true, requestKind = PASSKEY_ENTRY)

        composeTestRule.apply {
            onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.credential_manager_saving_passkey)).assertDoesNotExist()
        }
    }

    @Test
    fun savingAPasswordShowsTheProgressDialogWithItsMessage() {
        showScreen(showProgress = true, requestKind = PASSWORD_CREATION)

        composeTestRule.apply {
            onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.credential_manager_saving_password)).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.credential_manager_saving_passkey)).assertDoesNotExist()
        }
    }

    @Test
    fun signingInWithAPasswordShowsTheProgressDialogWithoutAMessage() {
        showScreen(showProgress = true, requestKind = PASSWORD_ENTRY)

        composeTestRule.apply {
            onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertIsDisplayed()
            onNodeWithText(getString(LocalizationR.string.credential_manager_saving_password)).assertDoesNotExist()
            onNodeWithText(getString(LocalizationR.string.credential_manager_saving_passkey)).assertDoesNotExist()
        }
    }

    @Test
    fun noProgressShowsNoDialog() {
        showScreen(showProgress = false, requestKind = PASSKEY_CREATION)

        composeTestRule.apply {
            onNode(hasProgressBarRangeInfo(ProgressBarRangeInfo.Indeterminate)).assertDoesNotExist()
            onNodeWithText(getString(LocalizationR.string.credential_manager_saving_passkey)).assertDoesNotExist()
        }
    }

    private fun showScreen(
        showProgress: Boolean,
        requestKind: CredentialManagerRequestKind,
    ) {
        composeTestRule.setContent {
            CredentialManagerScreen(
                state = CredentialManagerState(showProgress = showProgress),
                requestKind = requestKind,
                onIntent = {},
            )
        }
    }

    private fun getString(
        @StringRes resId: Int,
    ): String = InstrumentationRegistry.getInstrumentation().targetContext.getString(resId)
}
