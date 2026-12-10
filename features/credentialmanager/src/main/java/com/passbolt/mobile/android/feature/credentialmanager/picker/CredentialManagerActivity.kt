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

import android.content.Intent
import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy.CredentialManagerCallback
import com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy.ReturnCredentialResponseStrategy
import org.koin.android.ext.android.inject
import org.koin.android.scope.AndroidScopeComponent
import org.koin.androidx.scope.activityScope
import org.koin.core.parameter.parametersOf
import org.koin.core.qualifier.named
import org.koin.core.scope.Scope
import timber.log.Timber

class CredentialManagerActivity :
    ComponentActivity(),
    AndroidScopeComponent,
    CredentialManagerCallback {
    override val scope: Scope by activityScope()

    private val credentialManagerRequestReader: CredentialManagerRequestReader by inject()
    private val systemBiometricUnlock: SystemBiometricUnlock by inject()

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)

        val request = credentialManagerRequestReader.read(intent)
        if (request == null) {
            Timber.w("[CredMan] The picker was opened without a usable request, cancelling")
            systemBiometricUnlock.discardUnusedCipher()
            cancel()
            return
        }
        val returnCredentialResponseStrategy: ReturnCredentialResponseStrategy =
            scope.get(named(request.kind)) { parametersOf(this as CredentialManagerCallback) }

        setContent {
            CredentialManagerScreen(
                request = request,
                returnCredentialResponseStrategy = returnCredentialResponseStrategy,
                onCancel = ::cancel,
            )
        }
    }

    override fun setResultAndFinish(
        result: Int,
        resultIntent: Intent,
    ) {
        if (isFinishing) {
            Timber.d("[CredMan] The picker already answered, ignoring a second result")
            return
        }
        setResult(result, resultIntent)
        finish()
    }

    private fun cancel() {
        setResultAndFinish(RESULT_CANCELED, Intent())
    }

    companion object {
        internal const val EXTRA_REQUEST_KIND_NAME = "CREDENTIAL_MANAGER_REQUEST_KIND"
        internal const val EXTRA_RESOURCE_ID = "CREDENTIAL_MANAGER_RESOURCE_ID"
    }
}
