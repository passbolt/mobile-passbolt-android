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
import android.credentials.CreateCredentialException
import android.credentials.CreateCredentialResponse
import android.os.Build
import android.service.credentials.CredentialProviderService
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.filters.SdkSuppress
import com.google.common.truth.Truth.assertThat
import com.google.common.truth.Truth.assertWithMessage
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordSavedResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PublicKeyResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
@SdkSuppress(minSdkVersion = Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class ReturnPasswordCreationTest {
    @Test
    fun aSavedPasswordIsConfirmedWithAnEmptyCreateResponseAndResultOk() {
        val callback = RecordingCredentialManagerCallback()

        ReturnPasswordCreation(callback).returnResponse(PasswordSavedResponse)

        assertThat(callback.result).isEqualTo(Activity.RESULT_OK)
        assertThat(callback.answers).isEqualTo(1)
        val response =
            callback.resultIntent?.getParcelableExtra(
                CredentialProviderService.EXTRA_CREATE_CREDENTIAL_RESPONSE,
                CreateCredentialResponse::class.java,
            )
        assertThat(requireNotNull(response).data.isEmpty).isTrue()
    }

    @Test
    fun aResponseThatIsNotASavedPasswordCancelsWithoutAResponse() {
        assertCancelled(PublicKeyResponse(RESPONSE_JSON))
        assertCancelled(PasswordResponse(USER_NAME, PASSWORD))
    }

    @Test
    fun everyPasswordFailureIsAnUnknownCreateException() {
        PasswordFailure.entries.forEach { failure ->
            assertUnknownCreateException(failure)
        }
    }

    @Test
    fun aPasskeyFailureIsAnUnknownCreateException() {
        PasskeyFailure.entries.forEach { failure ->
            assertUnknownCreateException(failure)
        }
    }

    private fun assertCancelled(response: CredentialManagerResponse) {
        val callback = RecordingCredentialManagerCallback()

        ReturnPasswordCreation(callback).returnResponse(response)

        assertThat(callback.result).isEqualTo(Activity.RESULT_CANCELED)
        assertThat(callback.answers).isEqualTo(1)
        assertThat(callback.resultIntent?.hasExtra(CredentialProviderService.EXTRA_CREATE_CREDENTIAL_RESPONSE)).isFalse()
    }

    private fun assertUnknownCreateException(failure: CredentialManagerFailure) {
        val callback = RecordingCredentialManagerCallback()

        ReturnPasswordCreation(callback).returnFailure(failure)

        assertWithMessage(failure.toString()).that(callback.result).isEqualTo(Activity.RESULT_OK)
        val exception =
            callback.resultIntent?.getSerializableExtra(
                CredentialProviderService.EXTRA_CREATE_CREDENTIAL_EXCEPTION,
                CreateCredentialException::class.java,
            )
        assertWithMessage(failure.toString()).that(exception?.type).isEqualTo(CreateCredentialException.TYPE_UNKNOWN)
    }

    private companion object {
        private const val USER_NAME = "ada@passbolt.com"
        private const val PASSWORD = "correct horse battery staple"
        private const val RESPONSE_JSON = """{"id":"Y3JlZGVudGlhbC1pZA","type":"public-key"}"""
    }
}
