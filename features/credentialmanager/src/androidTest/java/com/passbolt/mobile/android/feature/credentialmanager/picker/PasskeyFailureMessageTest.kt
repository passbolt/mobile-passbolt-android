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
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.CREATION_OPTIONS_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.OWN_SERVER_REFUSED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEYS_DISABLED_BY_ADMINISTRATOR
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_ALREADY_EXISTS
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_INVALID
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PRF_REQUEST_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.RELYING_PARTY_NOT_ALLOWED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_DECRYPTION_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_VALIDATION_FAILURE
import org.junit.Test
import org.junit.runner.RunWith
import com.passbolt.mobile.android.core.localization.R as LocalizationR

@RunWith(AndroidJUnit4::class)
class PasskeyFailureMessageTest {
    private val context = InstrumentationRegistry.getInstrumentation().targetContext

    @Test
    fun everyFailureHasTheToastOfTheErrorTable() {
        val expected =
            mapOf(
                CREATION_OPTIONS_NOT_SUPPORTED to LocalizationR.string.credential_manager_algorithm_not_supported,
                PASSKEY_ALREADY_EXISTS to LocalizationR.string.credential_manager_passkey_already_exists,
                OWN_SERVER_REFUSED to LocalizationR.string.credential_manager_own_server_refused,
                RELYING_PARTY_NOT_ALLOWED to LocalizationR.string.credential_manager_relying_party_not_allowed,
                PASSKEY_SAVE_FAILED to LocalizationR.string.credential_manager_passkey_save_failed,
                SECRET_FETCH_FAILURE to LocalizationR.string.common_fetch_failure,
                SECRET_DECRYPTION_FAILURE to LocalizationR.string.common_decryption_failure,
                SECRET_VALIDATION_FAILURE to LocalizationR.string.common_fetch_failure,
                PRF_REQUEST_NOT_SUPPORTED to LocalizationR.string.credential_manager_prf_request_invalid,
                PRF_REQUEST_INVALID to LocalizationR.string.credential_manager_prf_request_invalid,
                PASSKEYS_DISABLED_BY_ADMINISTRATOR to LocalizationR.string.credential_manager_passkeys_disabled_by_administrator,
            )

        assertThat(expected.keys).containsExactlyElementsIn(PasskeyFailure.entries)
        expected.forEach { (failure, resId) ->
            assertThat(getPasskeyFailureMessage(context, failure)).isEqualTo(context.getString(resId))
        }
    }
}
