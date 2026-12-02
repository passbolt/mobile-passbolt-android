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

import com.google.common.truth.Truth.assertThat
import com.passbolt.mobile.android.core.webauthn.PasskeyRequestOptionsParser
import com.passbolt.mobile.android.domain.resources.actions.SecretPropertiesActionsInteractorFactory
import com.passbolt.mobile.android.feature.credentialmanager.CallerVerifier
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyMatcher
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEYS_DISABLED_BY_ADMINISTRATOR
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import kotlinx.coroutines.test.runTest
import org.junit.Test
import org.mockito.kotlin.mock
import org.mockito.kotlin.verifyNoInteractions
import org.mockito.kotlin.whenever

class PasskeyAssertionSignerSwitchTest {
    private val isPasskeyProviderEnabledUseCase = mock<IsPasskeyProviderEnabledUseCase>()
    private val passkeyRequestOptionsParser = mock<PasskeyRequestOptionsParser>()
    private val passkeyCandidatesProvider = mock<PasskeyCandidatesProvider>()
    private val callerVerifier = mock<CallerVerifier>()
    private val secretPropertiesActionsInteractorFactory = mock<SecretPropertiesActionsInteractorFactory>()

    private val signer =
        PasskeyAssertionSigner(
            isPasskeyProviderEnabledUseCase = isPasskeyProviderEnabledUseCase,
            passkeyRequestOptionsParser = passkeyRequestOptionsParser,
            passkeyCandidatesProvider = passkeyCandidatesProvider,
            passkeyMatcher = PasskeyMatcher(),
            callerVerifier = callerVerifier,
            secretPropertiesActionsInteractorFactory = secretPropertiesActionsInteractorFactory,
            passkeySecretValidator = mock(),
            assertionResponseBuilder = mock(),
            passkeyPrfEvaluator = mock(),
        )

    @Test
    fun `passkeys turned off by the administrator refuse the assertion before the request is read and the secret is fetched`() =
        runTest {
            whenever { isPasskeyProviderEnabledUseCase.execute(Unit) }
                .thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = false))

            val assertion = signer.sign(RESOURCE_ID, GET_REQUEST_JSON, CLIENT_DATA_HASH, DEFAULT_CALLER_IDENTITY)

            assertThat(assertion).isEqualTo(Refused(PASSKEYS_DISABLED_BY_ADMINISTRATOR))
            verifyNoInteractions(
                passkeyRequestOptionsParser,
                passkeyCandidatesProvider,
                callerVerifier,
                secretPropertiesActionsInteractorFactory,
            )
        }
}
