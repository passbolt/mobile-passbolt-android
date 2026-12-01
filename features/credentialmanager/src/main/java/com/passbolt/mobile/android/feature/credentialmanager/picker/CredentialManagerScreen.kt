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

import android.app.Activity
import android.widget.Toast
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.passbolt.mobile.android.core.compose.PassboltTheme
import com.passbolt.mobile.android.core.compose.SideEffectDispatcher
import com.passbolt.mobile.android.core.navigation.ActivityIntents
import com.passbolt.mobile.android.core.navigation.AppContext
import com.passbolt.mobile.android.core.security.flagsecure.FlagSecureEffect
import com.passbolt.mobile.android.core.ui.progressdialog.ProgressDialog
import com.passbolt.mobile.android.feature.authentication.compose.AuthenticationHandler
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSKEY_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_CREATION
import com.passbolt.mobile.android.feature.credentialmanager.CredentialManagerRequestKind.PASSWORD_ENTRY
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.AuthenticationDismissed
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.DismissMetadataKeyDialog
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.Initialize
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.MfaClosed
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.TrustNewMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.TrustedMetadataKeyDeleted
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.UserAuthenticated
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.Cancel
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.NavigateToAuth
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.responsestrategy.ReturnCredentialResponseStrategy
import com.passbolt.mobile.android.feature.metadatakeytrust.NewMetadataKeyTrustDialog
import com.passbolt.mobile.android.feature.metadatakeytrust.TrustedMetadataKeyDeletedDialog
import org.koin.androidx.compose.koinViewModel
import org.koin.core.parameter.parametersOf
import com.passbolt.mobile.android.core.localization.R as LocalizationR

@Composable
internal fun CredentialManagerScreen(
    request: CredentialManagerRequest,
    returnCredentialResponseStrategy: ReturnCredentialResponseStrategy,
    onCancel: () -> Unit,
    viewModel: CredentialManagerViewModel = koinViewModel(parameters = { parametersOf(request) }),
) {
    val state by viewModel.viewState.collectAsStateWithLifecycle()
    val context = LocalContext.current

    val authLauncher =
        rememberLauncherForActivityResult(
            ActivityResultContracts.StartActivityForResult(),
        ) { result ->
            viewModel.onIntent(
                if (result.resultCode == Activity.RESULT_OK) UserAuthenticated else AuthenticationDismissed,
            )
        }

    FlagSecureEffect()
    AuthenticationHandler(
        onAuthenticationDismiss = { viewModel.onIntent(AuthenticationDismissed) },
        onMfaClose = { viewModel.onIntent(MfaClosed) },
    )

    LaunchedEffect(Unit) {
        viewModel.onIntent(Initialize)
    }

    SideEffectDispatcher(viewModel.sideEffect) { sideEffect ->
        when (sideEffect) {
            is NavigateToAuth ->
                authLauncher.launch(
                    ActivityIntents.authentication(
                        context,
                        sideEffect.authConfig,
                        appContext = AppContext.AUTOFILL,
                    ),
                )
            Cancel -> onCancel()
            is ReturnResponse -> returnCredentialResponseStrategy.returnResponse(sideEffect.response)
            is ReturnFailure -> {
                Toast
                    .makeText(context, getFailureMessage(context, sideEffect.failure), Toast.LENGTH_LONG)
                    .show()
                returnCredentialResponseStrategy.returnFailure(sideEffect.failure)
            }
        }
    }

    CredentialManagerScreen(
        state = state,
        requestKind = request.kind,
        onIntent = viewModel::onIntent,
    )
}

@Composable
internal fun CredentialManagerScreen(
    state: CredentialManagerState,
    requestKind: CredentialManagerRequestKind,
    onIntent: (CredentialManagerIntent) -> Unit,
) {
    PassboltTheme {
        ProgressDialog(
            isVisible = state.showProgress,
            message = progressMessage(requestKind),
        )

        state.metadataKeyModifiedDialog?.let { model ->
            NewMetadataKeyTrustDialog(
                newKeyToTrustModel = model,
                onTrustClick = { onIntent(TrustNewMetadataKey(model)) },
                onDismiss = { onIntent(DismissMetadataKeyDialog) },
            )
        }

        state.metadataKeyDeletedDialog?.let { model ->
            TrustedMetadataKeyDeletedDialog(
                trustedKeyDeletedModel = model,
                onTrustClick = { onIntent(TrustedMetadataKeyDeleted) },
                onDismiss = { onIntent(DismissMetadataKeyDialog) },
            )
        }
    }
}

@Composable
private fun progressMessage(requestKind: CredentialManagerRequestKind): String? =
    when (requestKind) {
        PASSKEY_CREATION -> stringResource(LocalizationR.string.credential_manager_saving_passkey)
        PASSWORD_CREATION -> stringResource(LocalizationR.string.credential_manager_saving_password)
        PASSKEY_ENTRY, PASSWORD_ENTRY -> null
    }
