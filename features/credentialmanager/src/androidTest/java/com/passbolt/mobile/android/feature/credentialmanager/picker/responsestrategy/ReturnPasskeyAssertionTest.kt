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
import android.credentials.GetCredentialException
import android.credentials.GetCredentialResponse
import android.os.Build
import android.service.credentials.CredentialProviderService
import androidx.credentials.PublicKeyCredential
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.common.truth.Truth.assertThat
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
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class ReturnPasskeyAssertionTest {
    private val callback = RecordingCredentialManagerCallback()
    private val strategy = ReturnPasskeyAssertion(callback)

    @Test
    fun anAssertionIsReturnedAsAPublicKeyCredentialWithResultOk() {
        strategy.returnResponse(PublicKeyResponse(ASSERTION_JSON))

        assertThat(callback.result).isEqualTo(Activity.RESULT_OK)
        assertThat(callback.answers).isEqualTo(1)
        val credential = returnedResponse().credential
        assertThat(credential.type).isEqualTo(PublicKeyCredential.TYPE_PUBLIC_KEY_CREDENTIAL)
        assertThat(credential.data.getString(AUTHENTICATION_RESPONSE_JSON_KEY)).isEqualTo(ASSERTION_JSON)
    }

    @Test
    fun aRefusedRelyingPartyIsANotAllowedDomError() {
        assertReturnedException(RELYING_PARTY_NOT_ALLOWED, "$DOM_EXCEPTION_TYPE/$NOT_ALLOWED_ERROR_TYPE")
    }

    @Test
    fun passkeysTurnedOffByTheAdministratorAreANotAllowedDomError() {
        assertReturnedException(PASSKEYS_DISABLED_BY_ADMINISTRATOR, "$DOM_EXCEPTION_TYPE/$NOT_ALLOWED_ERROR_TYPE")
    }

    @Test
    fun anUnsupportedPrfRequestIsANotSupportedDomError() {
        assertReturnedException(PRF_REQUEST_NOT_SUPPORTED, "$DOM_EXCEPTION_TYPE/$NOT_SUPPORTED_ERROR_TYPE")
    }

    @Test
    fun anInvalidPrfRequestIsASyntaxDomError() {
        assertReturnedException(PRF_REQUEST_INVALID, "$DOM_EXCEPTION_TYPE/$SYNTAX_ERROR_TYPE")
    }

    @Test
    fun secretFailuresAreUnknownGetExceptions() {
        assertReturnedException(SECRET_FETCH_FAILURE, GetCredentialException.TYPE_UNKNOWN)
        assertReturnedException(SECRET_DECRYPTION_FAILURE, GetCredentialException.TYPE_UNKNOWN)
        assertReturnedException(SECRET_VALIDATION_FAILURE, GetCredentialException.TYPE_UNKNOWN)
    }

    @Test
    fun registrationOnlyFailuresAreUnknownGetExceptions() {
        assertReturnedException(CREATION_OPTIONS_NOT_SUPPORTED, GetCredentialException.TYPE_UNKNOWN)
        assertReturnedException(PASSKEY_ALREADY_EXISTS, GetCredentialException.TYPE_UNKNOWN)
        assertReturnedException(OWN_SERVER_REFUSED, GetCredentialException.TYPE_UNKNOWN)
        assertReturnedException(PASSKEY_SAVE_FAILED, GetCredentialException.TYPE_UNKNOWN)
    }

    private fun assertReturnedException(
        failure: PasskeyFailure,
        expectedType: String,
    ) {
        val callback = RecordingCredentialManagerCallback()

        ReturnPasskeyAssertion(callback).returnFailure(failure)

        assertThat(callback.result).isEqualTo(Activity.RESULT_OK)
        val exception =
            callback.resultIntent?.getSerializableExtra(
                CredentialProviderService.EXTRA_GET_CREDENTIAL_EXCEPTION,
                GetCredentialException::class.java,
            )
        assertThat(exception?.type).isEqualTo(expectedType)
    }

    private fun returnedResponse(): GetCredentialResponse =
        requireNotNull(
            callback.resultIntent?.getParcelableExtra(
                CredentialProviderService.EXTRA_GET_CREDENTIAL_RESPONSE,
                GetCredentialResponse::class.java,
            ),
        )

    private companion object {
        private const val ASSERTION_JSON = """{"id":"Y3JlZGVudGlhbC1pZA","type":"public-key"}"""
        private const val AUTHENTICATION_RESPONSE_JSON_KEY = "androidx.credentials.BUNDLE_KEY_AUTHENTICATION_RESPONSE_JSON"
        private const val DOM_EXCEPTION_TYPE = "androidx.credentials.TYPE_GET_PUBLIC_KEY_CREDENTIAL_DOM_EXCEPTION"
        private const val NOT_ALLOWED_ERROR_TYPE = "androidx.credentials.TYPE_NOT_ALLOWED_ERROR"
        private const val NOT_SUPPORTED_ERROR_TYPE = "androidx.credentials.TYPE_NOT_SUPPORTED_ERROR"
        private const val SYNTAX_ERROR_TYPE = "androidx.credentials.TYPE_SYNTAX_ERROR"
    }
}
