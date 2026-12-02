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

import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy.CredentialManagerCallback
import com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy.ReturnCredentialResponseStrategy
import com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy.ReturnPasskeyAssertion
import com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy.ReturnPasskeyRegistration
import com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy.ReturnPasswordCreation
import com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy.ReturnPasswordCredential
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.viewModel
import org.koin.core.qualifier.named

internal fun Module.credentialManagerPickerModule() {
    factoryOf(::CredentialManagerRequestReader)
    factoryOf(::PasskeyRegistrationInteractor)
    factoryOf(::PasskeyAssertionSigner)
    factoryOf(::PasswordSelectionInteractor)
    factoryOf(::PasswordSaveInteractor)
    factoryOf(::SystemBiometricUnlock)

    viewModel { (request: CredentialManagerRequest) ->
        CredentialManagerViewModel(
            request = request,
            getSelectedAccountUseCase = get(),
            passkeyCandidatesProvider = get(),
            callerIdentityResolver = get(),
            isPasskeyProviderEnabledUseCase = get(),
            passkeyRegistrationInteractor = get(),
            passkeyAssertionSigner = get(),
            passwordSelectionInteractor = get(),
            passwordSaveInteractor = get(),
            metadataPrivateKeysHelperInteractor = get(),
            systemBiometricUnlock = get(),
            passphraseMemoryCache = get(),
            backendSessionResolver = get(),
            sessionRefreshTrackingFlow = get(),
            coroutineLaunchContext = get(),
        )
    }

    scope<CredentialManagerActivity> {
        scoped<ReturnCredentialResponseStrategy>(
            named(PASSKEY_CREATION),
        ) { (callback: CredentialManagerCallback) ->
            ReturnPasskeyRegistration(credentialManagerCallback = callback)
        }
        scoped<ReturnCredentialResponseStrategy>(
            named(PASSKEY_ENTRY),
        ) { (callback: CredentialManagerCallback) ->
            ReturnPasskeyAssertion(credentialManagerCallback = callback)
        }
        scoped<ReturnCredentialResponseStrategy>(
            named(PASSWORD_CREATION),
        ) { (callback: CredentialManagerCallback) ->
            ReturnPasswordCreation(credentialManagerCallback = callback)
        }
        scoped<ReturnCredentialResponseStrategy>(
            named(PASSWORD_ENTRY),
        ) { (callback: CredentialManagerCallback) ->
            ReturnPasswordCredential(credentialManagerCallback = callback)
        }
    }
}
