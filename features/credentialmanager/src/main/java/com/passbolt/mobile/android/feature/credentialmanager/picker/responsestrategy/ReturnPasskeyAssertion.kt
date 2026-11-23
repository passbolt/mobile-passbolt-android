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
import androidx.credentials.GetCredentialResponse
import androidx.credentials.PublicKeyCredential
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.exceptions.domerrors.NotAllowedError
import androidx.credentials.exceptions.publickeycredential.GetPublicKeyCredentialDomException
import androidx.credentials.provider.PendingIntentHandler
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.ALGORITHM_NOT_SUPPORTED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.OWN_SERVER_REFUSED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_ALREADY_EXISTS
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.RELYING_PARTY_NOT_ALLOWED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_DECRYPTION_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_VALIDATION_FAILURE

internal class ReturnPasskeyAssertion(
    private val credentialManagerCallback: CredentialManagerCallback,
) : ReturnPasskeyResponseStrategy {
    override fun returnResponse(responseJson: String) {
        val resultIntent = Intent()
        PendingIntentHandler.setGetCredentialResponse(resultIntent, GetCredentialResponse(PublicKeyCredential(responseJson)))
        credentialManagerCallback.setResultAndFinish(Activity.RESULT_OK, resultIntent)
    }

    override fun returnFailure(failure: PasskeyFailure) {
        val resultIntent = Intent()
        PendingIntentHandler.setGetCredentialException(resultIntent, getCredentialException(failure))
        credentialManagerCallback.setResultAndFinish(Activity.RESULT_OK, resultIntent)
    }

    private fun getCredentialException(failure: PasskeyFailure): GetCredentialException =
        when (failure) {
            RELYING_PARTY_NOT_ALLOWED -> GetPublicKeyCredentialDomException(NotAllowedError())
            SECRET_FETCH_FAILURE,
            SECRET_DECRYPTION_FAILURE,
            SECRET_VALIDATION_FAILURE,
            ALGORITHM_NOT_SUPPORTED,
            PASSKEY_ALREADY_EXISTS,
            OWN_SERVER_REFUSED,
            PASSKEY_SAVE_FAILED,
            -> GetCredentialUnknownException()
        }
}
