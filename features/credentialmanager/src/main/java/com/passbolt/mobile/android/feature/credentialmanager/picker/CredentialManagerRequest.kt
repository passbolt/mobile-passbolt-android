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

import androidx.credentials.provider.BiometricPromptResult
import androidx.credentials.provider.ProviderCreateCredentialRequest
import androidx.credentials.provider.ProviderGetCredentialRequest
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_ENTRY

internal sealed interface CredentialManagerRequest {
    val kind: CredentialManagerRequestKind
    val biometricPromptResult: BiometricPromptResult?

    data class PasskeyCreation(
        val request: ProviderCreateCredentialRequest,
    ) : CredentialManagerRequest {
        override val kind: CredentialManagerRequestKind = PASSKEY_CREATION
        override val biometricPromptResult: BiometricPromptResult?
            get() = request.biometricPromptResult
    }

    data class PasskeyEntry(
        val request: ProviderGetCredentialRequest,
        val resourceId: String,
    ) : CredentialManagerRequest {
        override val kind: CredentialManagerRequestKind = PASSKEY_ENTRY
        override val biometricPromptResult: BiometricPromptResult?
            get() = request.biometricPromptResult
    }

    data class PasswordCreation(
        val request: ProviderCreateCredentialRequest,
    ) : CredentialManagerRequest {
        override val kind: CredentialManagerRequestKind = PASSWORD_CREATION
        override val biometricPromptResult: BiometricPromptResult?
            get() = request.biometricPromptResult
    }

    data class PasswordEntry(
        val request: ProviderGetCredentialRequest,
        val resourceId: String,
    ) : CredentialManagerRequest {
        override val kind: CredentialManagerRequestKind = PASSWORD_ENTRY
        override val biometricPromptResult: BiometricPromptResult?
            get() = request.biometricPromptResult
    }
}
