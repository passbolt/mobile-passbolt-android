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

package com.passbolt.mobile.android.feature.authentication.auth

import com.passbolt.mobile.android.common.usecase.UserIdInput
import com.passbolt.mobile.android.core.idlingresource.SignInIdlingResource
import com.passbolt.mobile.android.core.mvp.authentication.MfaProvidersHandler
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.core.security.rootdetection.RootDetector
import com.passbolt.mobile.android.core.security.runtimeauth.RuntimeAuthenticatedFlag
import com.passbolt.mobile.android.domain.accounts.AuthenticatedAccountFlow
import com.passbolt.mobile.android.domain.accounts.usecase.GetAccountDataUseCase
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.accounts.usecase.SaveSelectedAccountUseCase
import com.passbolt.mobile.android.domain.accounts.usecase.SaveServerFingerprintUseCase
import com.passbolt.mobile.android.domain.auth.usecase.GetPassphraseUseCase
import com.passbolt.mobile.android.domain.auth.usecase.SaveMfaTokenUseCase
import com.passbolt.mobile.android.domain.auth.usecase.SaveSessionUseCase
import com.passbolt.mobile.android.domain.inappreview.usecase.InAppReviewInteractor
import com.passbolt.mobile.android.domain.preferences.PreferencesDefaults
import com.passbolt.mobile.android.domain.preferences.usecase.GetGlobalPreferencesUseCase
import com.passbolt.mobile.android.domain.privatekey.model.PrivateKey
import com.passbolt.mobile.android.domain.privatekey.usecase.GetPrivateKeyUseCase
import com.passbolt.mobile.android.encryptedstorage.biometric.BiometricCipher
import com.passbolt.mobile.android.feature.authentication.auth.challenge.MfaStatusProvider
import com.passbolt.mobile.android.feature.authentication.auth.usecase.BiometryInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetAndVerifyServerKeysAndTimeInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.LocalNetworkPermissionInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.PostSignInActionsInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.RefreshSessionUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.ServerKeysWarmup
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignOutUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.VerifyPassphraseUseCase
import com.passbolt.mobile.android.ui.GlobalPreferencesUiModel
import org.koin.core.Koin
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.dsl.module
import org.mockito.kotlin.any
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever

internal val testAuthModule =
    module {
        single { mock<GetAccountDataUseCase>() }
        single { mock<GetPrivateKeyUseCase>() }
        single { mock<VerifyPassphraseUseCase>() }
        single { mock<BiometricCipher>() }
        single { mock<GetPassphraseUseCase>() }
        single { mock<PassphraseMemoryCache>() }
        single { mock<RootDetector>() }
        single { mock<BiometryInteractor>() }
        single { mock<GetGlobalPreferencesUseCase>() }
        single { mock<SaveSessionUseCase>() }
        single { mock<SaveMfaTokenUseCase>() }
        single { mock<SaveSelectedAccountUseCase>() }
        single {
            AuthenticatedAccountFlow(
                mock<GetSelectedAccountUseCase> {
                    on { execute(Unit) } doReturn GetSelectedAccountUseCase.Output(null)
                },
            )
        }
        single { mock<SignOutUseCase>() }
        single { mock<SaveServerFingerprintUseCase>() }
        single { mock<MfaStatusProvider>() }
        single { mock<GetAndVerifyServerKeysAndTimeInteractor>() }
        single { mock<SignInVerifyInteractor>() }
        single { mock<InAppReviewInteractor>() }
        single { mock<PostSignInActionsInteractor>() }
        single { mock<RefreshSessionUseCase>() }
        single { mock<ServerKeysWarmup>() }
        single { mock<LocalNetworkPermissionInteractor>() }
        single { RuntimeAuthenticatedFlag() }
        singleOf(::SignInIdlingResource)
        factoryOf(::MfaProvidersHandler)
        factory { params ->
            AuthViewModel(
                authConfig = params.get(),
                userId = params.get(),
                appContext = params.get(),
                getAccountDataUseCase = get(),
                getPrivateKeyUseCase = get(),
                verifyPassphraseUseCase = get(),
                biometricCipher = get(),
                getPassphraseUseCase = get(),
                passphraseMemoryCache = get(),
                rootDetector = get(),
                biometryInteractor = get(),
                getGlobalPreferencesUseCase = get(),
                runtimeAuthenticatedFlag = get(),
                saveSessionUseCase = get(),
                saveMfaTokenUseCase = get(),
                saveSelectedAccountUseCase = get(),
                authenticatedAccountFlow = get(),
                signOutUseCase = get(),
                saveServerFingerprintUseCase = get(),
                mfaStatusProvider = get(),
                getAndVerifyServerKeysInteractor = get(),
                signInVerifyInteractor = get(),
                inAppReviewInteractor = get(),
                signInIdlingResource = get(),
                postSignInActionsInteractor = get(),
                refreshSessionUseCase = get(),
                mfaProvidersHandler = get(),
                serverKeysWarmup = get(),
                localNetworkPermissionInteractor = get(),
            )
        }
    }

internal fun Koin.setupDefaultMocks() {
    val getGlobalPreferencesUseCase: GetGlobalPreferencesUseCase = get()
    whenever(getGlobalPreferencesUseCase.execute(Unit)) doReturn
        GlobalPreferencesUiModel(
            areDebugLogsEnabled = false,
            debugLogFileCreationDateTime = null,
            debugLogLastAppVersion = null,
            isHideRootDialogEnabled = true,
            isAuthRequiredOnEveryEntry = true,
            apiFetchPageSize = PreferencesDefaults.API_FETCH_PAGE_SIZE,
            isApiFetchPageSizeManuallySet = false,
            accessibilityPoliciesConsentGiven = false,
            deprecatedOsWarningHiddenForSdk = null,
            isLocalNetworkPermissionDialogHidden = false,
            isCopyTotpOnAutofillEnabled = false,
        )

    val getAccountDataUseCase: GetAccountDataUseCase = get()
    whenever(getAccountDataUseCase.execute(UserIdInput(USER_ID))) doReturn accountData

    val getPrivateKeyUseCase: GetPrivateKeyUseCase = get()
    whenever(getPrivateKeyUseCase.execute(any())) doReturn GetPrivateKeyUseCase.Output(PrivateKey("privateKey"))

    val localNetworkPermissionInteractor: LocalNetworkPermissionInteractor = get()
    localNetworkPermissionInteractor.stub {
        onBlocking { shouldAskForPermission(any()) } doReturn false
    }
}

internal const val USER_ID = "test-user-id"

private val accountData =
    GetAccountDataUseCase.Output(
        firstName = "First",
        lastName = "Last",
        email = "test@passbolt.com",
        avatarUrl = "https://avatar.url",
        url = "https://passbolt.com",
        serverId = "server-id",
        label = "Test User",
        role = "user",
    )
