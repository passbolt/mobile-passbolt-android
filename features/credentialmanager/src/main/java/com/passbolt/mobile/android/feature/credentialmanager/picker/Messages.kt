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

import android.content.Context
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
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_DECRYPTION_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_MISSING
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_SAVE_FAILED
import com.passbolt.mobile.android.core.localization.R as LocalizationR

internal fun getFailureMessage(
    context: Context,
    failure: CredentialManagerFailure,
): String =
    when (failure) {
        is PasskeyFailure -> getPasskeyFailureMessage(context, failure)
        is PasswordFailure -> getPasswordFailureMessage(context, failure)
    }

internal fun getPasskeyFailureMessage(
    context: Context,
    failure: PasskeyFailure,
): String =
    context.getString(
        when (failure) {
            CREATION_OPTIONS_NOT_SUPPORTED -> LocalizationR.string.credential_manager_algorithm_not_supported
            PASSKEY_ALREADY_EXISTS -> LocalizationR.string.credential_manager_passkey_already_exists
            OWN_SERVER_REFUSED -> LocalizationR.string.credential_manager_own_server_refused
            RELYING_PARTY_NOT_ALLOWED -> LocalizationR.string.credential_manager_relying_party_not_allowed
            PASSKEY_SAVE_FAILED -> LocalizationR.string.credential_manager_passkey_save_failed
            SECRET_FETCH_FAILURE -> LocalizationR.string.common_fetch_failure
            SECRET_DECRYPTION_FAILURE -> LocalizationR.string.common_decryption_failure
            SECRET_VALIDATION_FAILURE -> LocalizationR.string.common_fetch_failure
            PRF_REQUEST_NOT_SUPPORTED,
            PRF_REQUEST_INVALID,
            -> LocalizationR.string.credential_manager_prf_request_invalid
            PASSKEYS_DISABLED_BY_ADMINISTRATOR -> LocalizationR.string.credential_manager_passkeys_disabled_by_administrator
        },
    )

internal fun getPasswordFailureMessage(
    context: Context,
    failure: PasswordFailure,
): String =
    context.getString(
        when (failure) {
            PASSWORD_FETCH_FAILURE -> LocalizationR.string.common_fetch_failure
            PASSWORD_DECRYPTION_FAILURE -> LocalizationR.string.common_decryption_failure
            PASSWORD_MISSING -> LocalizationR.string.credential_manager_password_missing
            PASSWORD_SAVE_FAILED -> LocalizationR.string.credential_manager_password_save_failed
        },
    )
