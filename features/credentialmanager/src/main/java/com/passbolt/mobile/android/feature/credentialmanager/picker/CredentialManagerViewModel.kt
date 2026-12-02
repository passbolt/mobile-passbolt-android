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

import androidx.credentials.CreatePasswordRequest
import androidx.credentials.CreatePublicKeyCredentialRequest
import androidx.credentials.GetPasswordOption
import androidx.credentials.GetPublicKeyCredentialOption
import androidx.credentials.provider.ProviderCreateCredentialRequest
import androidx.lifecycle.viewModelScope
import com.passbolt.mobile.android.core.compose.SideEffectViewModel
import com.passbolt.mobile.android.core.mvp.authentication.SessionRefreshTrackingFlow
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.RefreshPassphrase
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.RefreshSession
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.SignIn
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.metadata.interactor.MetadataPrivateKeysHelperInteractor
import com.passbolt.mobile.android.domain.metadata.interactor.MetadataPrivateKeysHelperInteractor.Output.CryptoFailure
import com.passbolt.mobile.android.domain.metadata.interactor.MetadataPrivateKeysHelperInteractor.Output.KeyUploadFailure
import com.passbolt.mobile.android.domain.metadata.interactor.MetadataPrivateKeysHelperInteractor.Output.Success
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.Ready
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.ServerUnavailable
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionReadiness.SignInRequired
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionResolver
import com.passbolt.mobile.android.feature.authentication.session.runAuthenticatedOperation
import com.passbolt.mobile.android.feature.credentialmanager.CallerIdentityResolver
import com.passbolt.mobile.android.feature.credentialmanager.PasskeyCandidatesProvider
import com.passbolt.mobile.android.feature.credentialmanager.picker.CeremonyOutcome.DeletedMetadataKeyPrompt
import com.passbolt.mobile.android.feature.credentialmanager.picker.CeremonyOutcome.Ended
import com.passbolt.mobile.android.feature.credentialmanager.picker.CeremonyOutcome.NewMetadataKeyPrompt
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.AuthenticationDismissed
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.DismissMetadataKeyDialog
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.Initialize
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.MfaClosed
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.TrustNewMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.TrustedMetadataKeyDeleted
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerIntent.UserAuthenticated
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasskeyCreation
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasskeyEntry
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasswordCreation
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerRequest.PasswordEntry
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PasswordSavedResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerResponse.PublicKeyResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.Cancel
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.NavigateToAuth
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnFailure
import com.passbolt.mobile.android.feature.credentialmanager.picker.CredentialManagerSideEffect.ReturnResponse
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.NoLongerMatching
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyAssertion.Signed
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEYS_DISABLED_BY_ADMINISTRATOR
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.PASSKEY_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyFailure.SECRET_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.DeletedMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.MalformedRequest
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.MetadataKeyToTrust
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Refused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.Registered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasskeyRegistrationResult.TypeNoLongerOffered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_FETCH_FAILURE
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordFailure.PASSWORD_SAVE_FAILED
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveDeletedMetadataKey
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveMetadataKeyToTrust
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveRefused
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.SaveTypeNoLongerOffered
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSaveResult.Saved
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.Selected
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.SelectionNoLongerMatching
import com.passbolt.mobile.android.feature.credentialmanager.picker.PasswordSelectionResult.SelectionRefused
import com.passbolt.mobile.android.feature.credentialmanager.usecase.IsPasskeyProviderEnabledUseCase
import com.passbolt.mobile.android.ui.NewMetadataKeyToTrustModel
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.launch
import timber.log.Timber

internal class CredentialManagerViewModel(
    private val request: CredentialManagerRequest,
    private val getSelectedAccountUseCase: GetSelectedAccountUseCase,
    private val passkeyCandidatesProvider: PasskeyCandidatesProvider,
    private val callerIdentityResolver: CallerIdentityResolver,
    private val isPasskeyProviderEnabledUseCase: IsPasskeyProviderEnabledUseCase,
    private val passkeyRegistrationInteractor: PasskeyRegistrationInteractor,
    private val passkeyAssertionSigner: PasskeyAssertionSigner,
    private val passwordSelectionInteractor: PasswordSelectionInteractor,
    private val passwordSaveInteractor: PasswordSaveInteractor,
    private val metadataPrivateKeysHelperInteractor: MetadataPrivateKeysHelperInteractor,
    private val systemBiometricUnlock: SystemBiometricUnlock,
    private val passphraseMemoryCache: PassphraseMemoryCache,
    private val backendSessionResolver: BackendSessionResolver,
    private val sessionRefreshTrackingFlow: SessionRefreshTrackingFlow,
    private val coroutineLaunchContext: CoroutineLaunchContext,
) : SideEffectViewModel<CredentialManagerState, CredentialManagerSideEffect>(CredentialManagerState()) {
    private var isInitialized = false

    @Volatile
    private var ceremony: Job? = null

    @Volatile
    private var isMetadataKeyPromptUsed = false

    fun onIntent(intent: CredentialManagerIntent) {
        when (intent) {
            Initialize -> initialize()
            UserAuthenticated -> userAuthenticated()
            AuthenticationDismissed -> authenticationDismissed()
            MfaClosed -> mfaClosed()
            is TrustNewMetadataKey -> trustNewMetadataKey(intent.model)
            TrustedMetadataKeyDeleted -> trustedMetadataKeyDeleted()
            DismissMetadataKeyDialog -> dismissMetadataKeyDialog()
        }
    }

    private fun initialize() {
        if (isInitialized) {
            return
        }
        isInitialized = true
        viewModelScope.launch(coroutineLaunchContext.io) {
            val selectedAccount = getSelectedAccountUseCase.execute(Unit).selectedAccount
            when {
                selectedAccount == null -> {
                    Timber.d("[CredMan] No selected account, cancelling the %s request", request.kind)
                    systemBiometricUnlock.discardUnusedCipher()
                    emitSideEffect(Cancel)
                }
                !isResolvable(request) -> {
                    Timber.d("[CredMan] The %s request does not resolve to a local resource, cancelling", request.kind)
                    systemBiometricUnlock.discardUnusedCipher()
                    emitSideEffect(Cancel)
                }
                else -> verifyUnlessRefused(selectedAccount)
            }
        }
    }

    private suspend fun verifyUnlessRefused(selectedAccount: String) {
        val refusal = requestRefusal()
        if (refusal != null) {
            refuseBeforeUnlock(refusal)
        } else {
            verifyUser(selectedAccount)
        }
    }

    private fun refuseBeforeUnlock(refusal: CredentialManagerSideEffect) {
        Timber.w("[CredMan] The %s request is refused before the vault is unlocked", request.kind)
        systemBiometricUnlock.discardUnusedCipher()
        emitSideEffect(refusal)
    }

    private suspend fun verifyUser(selectedAccount: String) {
        if (systemBiometricUnlock.unlock(selectedAccount, request.biometricPromptResult)) {
            verifiedBySystemPrompt()
        } else {
            emitSideEffect(verificationSideEffect())
        }
    }

    private suspend fun requestRefusal(): CredentialManagerSideEffect? =
        when (request) {
            is PasskeyCreation -> passkeySwitchRefusal() ?: passkeyCreationRefusal(request.request)
            is PasskeyEntry -> passkeySwitchRefusal()
            is PasswordCreation, is PasswordEntry -> null
        }

    private suspend fun passkeySwitchRefusal(): CredentialManagerSideEffect? =
        if (isPasskeyProviderEnabledUseCase.execute(Unit).isEnabled) {
            null
        } else {
            ReturnFailure(PASSKEYS_DISABLED_BY_ADMINISTRATOR)
        }

    private fun passkeyCreationRefusal(providerRequest: ProviderCreateCredentialRequest): CredentialManagerSideEffect? {
        val callingRequest = providerRequest.callingRequest as? CreatePublicKeyCredentialRequest
        val callerIdentity = callerIdentityResolver.resolve(providerRequest.callingAppInfo)
        return if (callingRequest == null || callerIdentity == null) {
            null
        } else {
            passkeyRegistrationInteractor
                .requestRefusal(callingRequest.requestJson, callerIdentity)
                ?.let(::registrationSideEffect)
        }
    }

    private suspend fun verifiedBySystemPrompt() {
        when (backendSessionResolver.resolve()) {
            Ready -> {
                Timber.d("[CredMan] System biometric prompt verified the user, the %s ceremony started without a screen", request.kind)
                startCeremony()
            }
            SignInRequired -> {
                Timber.d("[CredMan] System biometric prompt verified the user, backend session needs a sign in, refreshing the session")
                emitSideEffect(NavigateToAuth(RefreshSession))
            }
            ServerUnavailable -> {
                Timber.w("[CredMan] The server is unavailable after the system biometric prompt, failing the %s request", request.kind)
                emitSideEffect(ReturnFailure(ceremonyFailure()))
            }
        }
    }

    private suspend fun isResolvable(request: CredentialManagerRequest): Boolean =
        when (request) {
            is PasskeyCreation, is PasswordCreation -> true
            is PasskeyEntry -> passkeyCandidatesProvider.passkeyById(request.resourceId) != null
            is PasswordEntry -> isSelectable(request)
        }

    private suspend fun isSelectable(entry: PasswordEntry): Boolean {
        val option = passwordOption(entry)
        val callerIdentity = callerIdentityResolver.resolve(entry.request.callingAppInfo)
        return option != null &&
            callerIdentity != null &&
            passwordSelectionInteractor.isSelectable(entry.resourceId, option.allowedUserIds, callerIdentity)
    }

    private fun passwordOption(entry: PasswordEntry): GetPasswordOption? {
        val credentialOptions = entry.request.credentialOptions
        return credentialOptions.filterIsInstance<GetPasswordOption>().firstOrNull()
    }

    private suspend fun verificationSideEffect(): CredentialManagerSideEffect =
        if (!passphraseMemoryCache.hasPassphrase()) {
            Timber.d("[CredMan] No cached passphrase, verifying the user with a sign in")
            NavigateToAuth(SignIn)
        } else {
            when (backendSessionResolver.resolve()) {
                Ready -> {
                    Timber.d("[CredMan] Passphrase cached and backend session valid, verifying the user with a passphrase refresh")
                    NavigateToAuth(RefreshPassphrase)
                }
                SignInRequired -> {
                    Timber.d("[CredMan] Passphrase cached, backend session needs a sign in, verifying with a session refresh")
                    NavigateToAuth(RefreshSession)
                }
                ServerUnavailable -> {
                    Timber.w("[CredMan] The server is unavailable, failing the %s request before verification", request.kind)
                    ReturnFailure(ceremonyFailure())
                }
            }
        }

    private fun ceremonyFailure(): CredentialManagerFailure =
        when (request) {
            is PasskeyCreation -> PASSKEY_SAVE_FAILED
            is PasskeyEntry -> SECRET_FETCH_FAILURE
            is PasswordCreation -> PASSWORD_SAVE_FAILED
            is PasswordEntry -> PASSWORD_FETCH_FAILURE
        }

    private fun userAuthenticated() {
        if (ceremony != null) {
            Timber.d("[CredMan] The %s ceremony already started, ignoring a repeated verification", request.kind)
            return
        }
        Timber.d("[CredMan] User verified, the %s ceremony started", request.kind)
        startCeremony()
    }

    private fun startCeremony() {
        updateViewState { copy(showProgress = true) }
        ceremony =
            viewModelScope.launch(coroutineLaunchContext.io) {
                val outcome =
                    try {
                        when (request) {
                            is PasskeyCreation -> registrationOutcome(request.request)
                            is PasskeyEntry -> Ended(assertionOutcome(request))
                            is PasswordCreation -> saveOutcome(request.request)
                            is PasswordEntry -> Ended(selectionOutcome(request))
                        }
                    } finally {
                        updateViewState { copy(showProgress = false) }
                    }
                conclude(outcome)
            }
    }

    private fun conclude(outcome: CeremonyOutcome) {
        when (outcome) {
            is Ended -> emitSideEffect(outcome.sideEffect)
            is NewMetadataKeyPrompt -> updateViewState { copy(metadataKeyModifiedDialog = outcome.keyToTrust) }
            is DeletedMetadataKeyPrompt -> updateViewState { copy(metadataKeyDeletedDialog = outcome.deletedKey) }
        }
    }

    private suspend fun registrationOutcome(providerRequest: ProviderCreateCredentialRequest): CeremonyOutcome {
        val callingRequest = providerRequest.callingRequest as? CreatePublicKeyCredentialRequest
        if (callingRequest == null) {
            Timber.w("[CredMan] The creation request is not a passkey request, cancelling")
            return Ended(Cancel)
        }
        val callerIdentity = callerIdentityResolver.resolve(providerRequest.callingAppInfo)
        if (callerIdentity == null) {
            Timber.w("[CredMan] The caller of the creation request cannot be identified, cancelling")
            return Ended(Cancel)
        }
        val registration = ceremonyOutcome { passkeyRegistrationInteractor.register(callingRequest.requestJson, callerIdentity) }
        return when (registration) {
            is MetadataKeyToTrust -> metadataKeyPromptOnce(NewMetadataKeyPrompt(registration.keyToTrust))
            is DeletedMetadataKey -> metadataKeyPromptOnce(DeletedMetadataKeyPrompt(registration.deletedKey))
            is Registered, is Refused, TypeNoLongerOffered, MalformedRequest, null -> Ended(registrationSideEffect(registration))
        }
    }

    private fun registrationSideEffect(registration: PasskeyRegistrationResult?): CredentialManagerSideEffect =
        when (registration) {
            is Registered -> ReturnResponse(PublicKeyResponse(registration.responseJson))
            is Refused -> ReturnFailure(registration.failure)
            is MetadataKeyToTrust, is DeletedMetadataKey -> ReturnFailure(PASSKEY_SAVE_FAILED)
            TypeNoLongerOffered, MalformedRequest, null -> Cancel
        }

    private fun metadataKeyPromptOnce(prompt: CeremonyOutcome): CeremonyOutcome =
        if (isMetadataKeyPromptUsed) {
            Timber.w("[CredMan] The metadata key has to be reviewed a second time, failing the %s request", request.kind)
            Ended(ReturnFailure(ceremonyFailure()))
        } else {
            Timber.d("[CredMan] The metadata key has to be reviewed, asking the user before the %s ceremony is repeated", request.kind)
            isMetadataKeyPromptUsed = true
            prompt
        }

    private fun trustNewMetadataKey(model: NewMetadataKeyToTrustModel) {
        if (viewState.value.metadataKeyModifiedDialog == null) {
            Timber.d("[CredMan] No new metadata key is waiting to be trusted, ignoring")
            return
        }
        updateViewState { copy(metadataKeyModifiedDialog = null) }
        repeatCeremonyAfter { isNewMetadataKeyTrusted(model) }
    }

    private suspend fun isNewMetadataKeyTrusted(model: NewMetadataKeyToTrustModel): Boolean =
        when (runAuthenticatedOperation { metadataPrivateKeysHelperInteractor.trustNewKey(model) }) {
            is Success -> true
            is CryptoFailure, is KeyUploadFailure -> false
        }

    private fun trustedMetadataKeyDeleted() {
        if (viewState.value.metadataKeyDeletedDialog == null) {
            Timber.d("[CredMan] No deleted metadata key is waiting to be confirmed, ignoring")
            return
        }
        updateViewState { copy(metadataKeyDeletedDialog = null) }
        repeatCeremonyAfter {
            metadataPrivateKeysHelperInteractor.deletedTrustedMetadataPrivateKey()
            true
        }
    }

    private fun repeatCeremonyAfter(isMetadataKeyAccepted: suspend () -> Boolean) {
        updateViewState { copy(showProgress = true) }
        ceremony =
            viewModelScope.launch(coroutineLaunchContext.io) {
                if (ceremonyOutcome(isMetadataKeyAccepted) == true) {
                    Timber.d("[CredMan] The metadata key is accepted, repeating the %s ceremony", request.kind)
                    startCeremony()
                } else {
                    Timber.e("[CredMan] The metadata key could not be accepted, failing the %s request", request.kind)
                    updateViewState { copy(showProgress = false) }
                    emitSideEffect(ReturnFailure(ceremonyFailure()))
                }
            }
    }

    private fun dismissMetadataKeyDialog() {
        Timber.d("[CredMan] The metadata key dialog was dismissed, cancelling the %s request", request.kind)
        updateViewState { copy(metadataKeyModifiedDialog = null, metadataKeyDeletedDialog = null) }
        emitSideEffect(Cancel)
    }

    private suspend fun assertionOutcome(entry: PasskeyEntry): CredentialManagerSideEffect {
        val credentialOptions = entry.request.credentialOptions
        val option = credentialOptions.filterIsInstance<GetPublicKeyCredentialOption>().firstOrNull()
        if (option == null) {
            Timber.w("[CredMan] The get request carries no passkey option, cancelling")
            return Cancel
        }
        val callerIdentity = callerIdentityResolver.resolve(entry.request.callingAppInfo)
        if (callerIdentity == null) {
            Timber.w("[CredMan] The caller of the get request cannot be identified, cancelling")
            return Cancel
        }
        val assertion =
            ceremonyOutcome {
                passkeyAssertionSigner.sign(
                    resourceId = entry.resourceId,
                    requestJson = option.requestJson,
                    suppliedClientDataHash = option.clientDataHash,
                    callerIdentity = callerIdentity,
                )
            }
        return when (assertion) {
            is Signed -> ReturnResponse(PublicKeyResponse(assertion.responseJson))
            is PasskeyAssertion.Refused -> ReturnFailure(assertion.failure)
            NoLongerMatching, PasskeyAssertion.MalformedRequest, null -> Cancel
        }
    }

    private suspend fun saveOutcome(providerRequest: ProviderCreateCredentialRequest): CeremonyOutcome {
        val callingRequest = providerRequest.callingRequest as? CreatePasswordRequest
        if (callingRequest == null) {
            Timber.w("[CredMan] The creation request is not a password request, cancelling")
            return Ended(Cancel)
        }
        val callerIdentity = callerIdentityResolver.resolve(providerRequest.callingAppInfo)
        if (callerIdentity == null) {
            Timber.w("[CredMan] The caller of the creation request cannot be identified, cancelling")
            return Ended(Cancel)
        }
        val save =
            ceremonyOutcome {
                passwordSaveInteractor.save(
                    userName = callingRequest.id,
                    password = callingRequest.password,
                    callerIdentity = callerIdentity,
                )
            }
        return when (save) {
            Saved -> Ended(ReturnResponse(PasswordSavedResponse))
            is SaveRefused -> Ended(ReturnFailure(save.failure))
            is SaveMetadataKeyToTrust -> metadataKeyPromptOnce(NewMetadataKeyPrompt(save.keyToTrust))
            is SaveDeletedMetadataKey -> metadataKeyPromptOnce(DeletedMetadataKeyPrompt(save.deletedKey))
            SaveTypeNoLongerOffered, null -> Ended(Cancel)
        }
    }

    private suspend fun selectionOutcome(entry: PasswordEntry): CredentialManagerSideEffect {
        val option = passwordOption(entry)
        if (option == null) {
            Timber.w("[CredMan] The get request carries no password option, cancelling")
            return Cancel
        }
        val callerIdentity = callerIdentityResolver.resolve(entry.request.callingAppInfo)
        if (callerIdentity == null) {
            Timber.w("[CredMan] The caller of the get request cannot be identified, cancelling")
            return Cancel
        }
        val selection =
            ceremonyOutcome {
                passwordSelectionInteractor.select(
                    resourceId = entry.resourceId,
                    allowedUserNames = option.allowedUserIds,
                    callerIdentity = callerIdentity,
                )
            }
        return when (selection) {
            is Selected -> ReturnResponse(PasswordResponse(selection.userName, selection.password))
            is SelectionRefused -> ReturnFailure(selection.failure)
            SelectionNoLongerMatching, null -> Cancel
        }
    }

    private suspend fun <OUTCOME> ceremonyOutcome(ceremony: suspend () -> OUTCOME): OUTCOME? =
        try {
            ceremony()
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Timber.e(exception, "[CredMan] The %s ceremony failed unexpectedly, cancelling", request.kind)
            null
        }

    private fun authenticationDismissed() {
        val runningCeremony = ceremony
        when {
            runningCeremony == null -> {
                Timber.d("[CredMan] Authentication dismissed, cancelling the %s request", request.kind)
                emitSideEffect(Cancel)
            }
            runningCeremony.isActive -> {
                Timber.d("[CredMan] Re-authentication dismissed, cancelling the %s ceremony", request.kind)
                abandon(runningCeremony)
                emitSideEffect(Cancel)
            }
            else -> Timber.d("[CredMan] Authentication dismissed after the %s ceremony ended, ignoring", request.kind)
        }
    }

    private fun mfaClosed() {
        val runningCeremony = ceremony
        if (runningCeremony?.isActive == true) {
            Timber.w("[CredMan] MFA closed, failing the %s ceremony", request.kind)
            abandon(runningCeremony)
            emitSideEffect(ReturnFailure(ceremonyFailure()))
        } else {
            Timber.d("[CredMan] MFA closed outside a running %s ceremony, ignoring", request.kind)
        }
    }

    private fun abandon(runningCeremony: Job) {
        runningCeremony.cancel()
        updateViewState { copy(showProgress = false) }
        sessionRefreshTrackingFlow.notifySessionRefreshAbandoned()
    }
}
