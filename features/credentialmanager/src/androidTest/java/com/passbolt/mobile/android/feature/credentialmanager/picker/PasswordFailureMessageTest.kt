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

import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_DECRYPTION_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_MISSING
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_SAVE_FAILED
import org.junit.Test
import org.junit.runner.RunWith
import com.passbolt.mobile.android.core.localization.R as LocalizationR

@RunWith(AndroidJUnit4::class)
class PasswordFailureMessageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyPasswordFailureHasTheToastOfTheFailureTable() {
        val expected =
            mapOf(
                PASSWORD_FETCH_FAILURE to LocalizationR.string.common_fetch_failure,
                PASSWORD_DECRYPTION_FAILURE to LocalizationR.string.common_decryption_failure,
                PASSWORD_MISSING to LocalizationR.string.credential_manager_password_missing,
                PASSWORD_SAVE_FAILED to LocalizationR.string.credential_manager_password_save_failed,
            )

        assertThat(expected.keys).containsExactlyElementsIn(PasswordFailure.entries)
        expected.forEach { (failure, resId) ->
            assertThat(getPasswordFailureMessage(context, failure)).isEqualTo(context.getString(resId))
        }
    }

    @Test
    fun aFailureOfEitherFamilyIsDispatchedToItsOwnMessage() {
        assertThat(getFailureMessage(context, PASSWORD_SAVE_FAILED))
            .isEqualTo(context.getString(LocalizationR.string.credential_manager_password_save_failed))
        assertThat(getFailureMessage(context, PASSKEY_SAVE_FAILED))
            .isEqualTo(context.getString(LocalizationR.string.credential_manager_passkey_save_failed))
    }
}
