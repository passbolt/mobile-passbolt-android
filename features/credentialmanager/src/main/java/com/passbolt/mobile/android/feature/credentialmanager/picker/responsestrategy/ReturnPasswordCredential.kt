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
import androidx.credentials.PasswordCredential
import androidx.credentials.exceptions.GetCredentialUnknownException
import androidx.credentials.provider.PendingIntentHandler
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordSavedResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PublicKeyResponse
import timber.log.Timber

internal class ReturnPasswordCredential(
    private val credentialManagerCallback: CredentialManagerCallback,
) : ReturnCredentialResponseStrategy {
    override fun returnResponse(response: CredentialManagerResponse) {
        when (response) {
            is PasswordResponse -> {
                val resultIntent = Intent()
                PendingIntentHandler.setGetCredentialResponse(
                    resultIntent,
                    GetCredentialResponse(PasswordCredential(response.userName, response.password)),
                )
                credentialManagerCallback.setResultAndFinish(Activity.RESULT_OK, resultIntent)
            }
            is PublicKeyResponse, PasswordSavedResponse -> {
                Timber.w("[CredMan] The response is not a password credential, cancelling")
                credentialManagerCallback.setResultAndFinish(Activity.RESULT_CANCELED, Intent())
            }
        }
    }

    override fun returnFailure(failure: CredentialManagerFailure) {
        val resultIntent = Intent()
        PendingIntentHandler.setGetCredentialException(resultIntent, GetCredentialUnknownException())
        credentialManagerCallback.setResultAndFinish(Activity.RESULT_OK, resultIntent)
    }
}
