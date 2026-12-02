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

package com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy

import android.app.Activity
import android.content.Intent
import androidx.credentials.CreatePublicKeyCredentialResponse
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.CreateCredentialUnknownException
import androidx.credentials.exceptions.domerrors.InvalidStateError
import androidx.credentials.exceptions.domerrors.NotAllowedError
import androidx.credentials.exceptions.domerrors.NotSupportedError
import androidx.credentials.exceptions.domerrors.SyntaxError
import androidx.credentials.exceptions.publickeycredential.CreatePublicKeyCredentialDomException
import androidx.credentials.provider.PendingIntentHandler
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordSavedResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PublicKeyResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure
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
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure
import timber.log.Timber

internal class ReturnPasskeyRegistration(
    private val credentialManagerCallback: CredentialManagerCallback,
) : ReturnCredentialResponseStrategy {
    override fun returnResponse(response: CredentialManagerResponse) {
        when (response) {
            is PublicKeyResponse -> {
                val resultIntent = Intent()
                PendingIntentHandler.setCreateCredentialResponse(
                    resultIntent,
                    CreatePublicKeyCredentialResponse(response.responseJson),
                )
                credentialManagerCallback.setResultAndFinish(Activity.RESULT_OK, resultIntent)
            }
            is PasswordResponse, PasswordSavedResponse -> {
                Timber.w("[CredMan] The response is not a passkey registration, cancelling")
                credentialManagerCallback.setResultAndFinish(Activity.RESULT_CANCELED, Intent())
            }
        }
    }

    override fun returnFailure(failure: CredentialManagerFailure) {
        val exception =
            when (failure) {
                is PasskeyFailure -> createCredentialException(failure)
                is PasswordFailure -> CreateCredentialUnknownException()
            }
        val resultIntent = Intent()
        PendingIntentHandler.setCreateCredentialException(resultIntent, exception)
        credentialManagerCallback.setResultAndFinish(Activity.RESULT_OK, resultIntent)
    }

    private fun createCredentialException(failure: PasskeyFailure): CreateCredentialException =
        when (failure) {
            CREATION_OPTIONS_NOT_SUPPORTED,
            PRF_REQUEST_NOT_SUPPORTED,
            -> CreatePublicKeyCredentialDomException(NotSupportedError())
            PRF_REQUEST_INVALID -> CreatePublicKeyCredentialDomException(SyntaxError())
            PASSKEY_ALREADY_EXISTS -> CreatePublicKeyCredentialDomException(InvalidStateError())
            OWN_SERVER_REFUSED,
            RELYING_PARTY_NOT_ALLOWED,
            PASSKEYS_DISABLED_BY_ADMINISTRATOR,
            -> CreatePublicKeyCredentialDomException(NotAllowedError())
            PASSKEY_SAVE_FAILED,
            SECRET_FETCH_FAILURE,
            SECRET_DECRYPTION_FAILURE,
            SECRET_VALIDATION_FAILURE,
            -> CreateCredentialUnknownException()
        }
}
