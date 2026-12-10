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

import androidx.credentials.CreateCredentialRequest
import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.CredentialOption
import androidx.credentials.GetPasswordOption
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.provider.BiometricPromptResult
import androidx.credentials.provider.ProviderCreateCredentialRequest
import androidx.credentials.provider.ProviderGetCredentialRequest
import com.passbolt.mobile.android.commontest.TestCoroutineLaunchContext
import com.passbolt.mobile.android.core.mvp.authentication.SessionRefreshTrackingFlow
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller.Browser
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.metadata.interactor.MetadataPrivateKeysHelperInteractor
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.Ready
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionResolver
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentity
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentityResolver
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidate
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasskeyCreation
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasskeyEntry
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasswordCreation
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasswordEntry
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import com.passbolt.mobile.android.supportedresourceTypes.ContentType.V5Passkey
import com.passbolt.mobile.android.ui.MetadataJsonModel
import com.passbolt.mobile.android.ui.ResourcePermission
import com.passbolt.mobile.android.ui.ResourceUiModel
import org.koin.core.Koin
import org.koin.core.module.dsl.factoryOf
import org.koin.dsl.bind
import org.koin.dsl.module
import org.mockito.kotlin.any
import org.mockito.kotlin.anyOrNull
import org.mockito.kotlin.doReturn
import org.mockito.kotlin.mock
import org.mockito.kotlin.stub
import org.mockito.kotlin.whenever
import java.time.ZonedDateTime

internal const val SELECTED_ACCOUNT = "user-id"
internal const val RESOURCE_ID = "0f3a5b2c-1d4e-4f60-8a7b-9c0d1e2f3a4b"
internal const val REQUEST_JSON = """{"rp":{"id":"example.com","name":"Example"},"user":{"id":"dXNlci0x"},"challenge":"AAECAw"}"""
internal const val GET_REQUEST_JSON = """{"rpId":"example.com","challenge":"AAECAw"}"""
internal const val RESPONSE_JSON = """{"id":"AAECAwQFBgcICQoLDA0ODxAREhMUFRYXGBkaGxwdHh8","type":"public-key"}"""
internal const val PASSWORD_USER_NAME = "ada@passbolt.com"
internal const val USER_PASSWORD = "correct horse battery staple"

internal val CLIENT_DATA_HASH = ByteArray(32) { 7 }
internal val ALLOWED_USER_NAMES = setOf(PASSWORD_USER_NAME)

internal val DEFAULT_CALLER_IDENTITY =
    CallerIdentity(
        caller = Browser("https://example.com"),
        signingCertificateFingerprints =
            listOf("14:6D:E9:83:C5:73:06:50:D8:EE:B9:95:2F:34:FC:64:16:A0:83:42:E6:1D:BE:A8:8A:04:96:B2:3F:CF:44:E5"),
    )

internal val DEFAULT_PASSKEY =
    PasskeyCandidate(
        resource =
            ResourceUiModel(
                resourceId = RESOURCE_ID,
                resourceTypeId = "resource-type-id",
                slug = V5Passkey.slug,
                folderId = null,
                permission = ResourcePermission.READ,
                favouriteId = null,
                modified = ZonedDateTime.now(),
                expiry = null,
                metadataKeyId = null,
                metadataKeyType = null,
                metadataJsonModel = MetadataJsonModel("{}"),
            ),
        name = "Example",
        rpId = "example.com",
        credentialId = "Y3JlZGVudGlhbC1pZA",
        userName = "alice",
        userHandle = "dXNlci1oYW5kbGU",
    )

internal val testModule =
    module {
        single { mock<GetSelectedAccountUseCase>() }
        single { mock<PasskeyCandidatesProvider>() }
        single { mock<CallerIdentityResolver>() }
        single { mock<IsPasskeyProviderEnabledUseCase>() }
        single { mock<PasskeyRegistrationInteractor>() }
        single { mock<PasskeyAssertionSigner>() }
        single { mock<PasswordSelectionInteractor>() }
        single { mock<PasswordSaveInteractor>() }
        single { mock<MetadataPrivateKeysHelperInteractor>() }
        single { mock<SystemBiometricUnlock>() }
        single { mock<PassphraseMemoryCache>() }
        single { mock<BackendSessionResolver>() }
        single { mock<SessionRefreshTrackingFlow>() }
        factoryOf(::TestCoroutineLaunchContext) bind CoroutineLaunchContext::class
        factory { (request: CredentialManagerRequest) ->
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
    }

internal fun Koin.setupDefaultMocks() {
    get<GetSelectedAccountUseCase>().stub {
        on { execute(Unit) } doReturn GetSelectedAccountUseCase.Output(SELECTED_ACCOUNT)
    }
    whenever { get<PasskeyCandidatesProvider>().passkeyById(RESOURCE_ID) }.thenReturn(DEFAULT_PASSKEY)
    get<CallerIdentityResolver>().stub {
        on { resolve(any()) } doReturn DEFAULT_CALLER_IDENTITY
    }
    whenever { get<IsPasskeyProviderEnabledUseCase>().execute(Unit) }.thenReturn(IsPasskeyProviderEnabledUseCase.Output(isEnabled = true))
    whenever { get<PasswordSelectionInteractor>().isSelectable(RESOURCE_ID, ALLOWED_USER_NAMES, DEFAULT_CALLER_IDENTITY) }.thenReturn(true)
    get<SystemBiometricUnlock>().stub {
        on { unlock(any(), anyOrNull()) } doReturn false
    }
    get<PassphraseMemoryCache>().stub {
        on { hasPassphrase() } doReturn false
    }
    whenever { get<BackendSessionResolver>().resolve() }.thenReturn(Ready)
}

internal fun passkeyEntry(
    options: List<CredentialOption> = listOf(publicKeyGetOption()),
    promptResult: BiometricPromptResult? = null,
) = PasskeyEntry(
    request =
        mock<ProviderGetCredentialRequest> {
            on { credentialOptions } doReturn options
            on { callingAppInfo } doReturn mock()
            on { biometricPromptResult } doReturn promptResult
        },
    resourceId = RESOURCE_ID,
)

private fun publicKeyGetOption() =
    mock<GetPublicKeyCredentialOption> {
        on { requestJson } doReturn GET_REQUEST_JSON
        on { clientDataHash } doReturn CLIENT_DATA_HASH
    }

internal fun passkeyCreation(
    callingCredentialRequest: CreateCredentialRequest = publicKeyCreationRequest(),
    promptResult: BiometricPromptResult? = null,
) = PasskeyCreation(
    request =
        mock<ProviderCreateCredentialRequest> {
            on { callingRequest } doReturn callingCredentialRequest
            on { callingAppInfo } doReturn mock()
            on { biometricPromptResult } doReturn promptResult
        },
)

private fun publicKeyCreationRequest() =
    mock<CreatePublicKeyCredentialRequest> {
        on { requestJson } doReturn REQUEST_JSON
    }

internal fun passwordEntry(
    options: List<CredentialOption> = listOf(passwordGetOption()),
    promptResult: BiometricPromptResult? = null,
) = PasswordEntry(
    request =
        mock<ProviderGetCredentialRequest> {
            on { credentialOptions } doReturn options
            on { callingAppInfo } doReturn mock()
            on { biometricPromptResult } doReturn promptResult
        },
    resourceId = RESOURCE_ID,
)

private fun passwordGetOption() =
    mock<GetPasswordOption> {
        on { allowedUserIds } doReturn ALLOWED_USER_NAMES
    }

internal fun passwordCreation(
    callingCredentialRequest: CreateCredentialRequest = passwordCreationRequest(),
    promptResult: BiometricPromptResult? = null,
) = PasswordCreation(
    request =
        mock<ProviderCreateCredentialRequest> {
            on { callingRequest } doReturn callingCredentialRequest
            on { callingAppInfo } doReturn mock()
            on { biometricPromptResult } doReturn promptResult
        },
)

private fun passwordCreationRequest() =
    mock<CreatePasswordRequest> {
        on { id } doReturn PASSWORD_USER_NAME
        on { password } doReturn USER_PASSWORD
    }
