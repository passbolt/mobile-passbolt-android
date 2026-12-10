package com.passbolt.mobile.android.feature.authentication.auth

import android.security.keystore.KeyPermanentlyInvalidatedException
import com.passbolt.mobile.android.common.extension.erase
import com.passbolt.mobile.android.common.usecase.UserIdInput
import com.passbolt.mobile.android.core.compose.SideEffectViewModel
import com.passbolt.mobile.android.core.idlingresource.SignInIdlingResource
import com.passbolt.mobile.android.core.mvp.authentication.AuthenticationState.Unauthenticated.Reason.Mfa.MfaProvider
import com.passbolt.mobile.android.core.mvp.authentication.AuthenticationState.Unauthenticated.Reason.Mfa.MfaProvider.DUO
import com.passbolt.mobile.android.core.mvp.authentication.AuthenticationState.Unauthenticated.Reason.Mfa.MfaProvider.TOTP
import com.passbolt.mobile.android.core.mvp.authentication.AuthenticationState.Unauthenticated.Reason.Mfa.MfaProvider.WEBAUTHN
import com.passbolt.mobile.android.core.mvp.authentication.AuthenticationState.Unauthenticated.Reason.Mfa.MfaProvider.YUBIKEY
import com.passbolt.mobile.android.core.mvp.authentication.MfaProvidersHandler
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.ManageAccount
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.Mfa
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.RefreshPassphrase
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.Setup
import com.passbolt.mobile.android.core.navigation.ActivityIntents.AuthConfig.Startup
import com.passbolt.mobile.android.core.navigation.AppContext
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.core.passphrasememorycache.PotentialPassphrase
import com.passbolt.mobile.android.core.passphrasememorycache.PotentialPassphrase.Passphrase
import com.passbolt.mobile.android.core.passphrasememorycache.usePassphraseCopy
import com.passbolt.mobile.android.core.security.rootdetection.RootDetector
import com.passbolt.mobile.android.core.security.runtimeauth.RuntimeAuthenticatedFlag
import com.passbolt.mobile.android.domain.accounts.AuthenticatedAccountFlow
import com.passbolt.mobile.android.domain.accounts.usecase.GetAccountDataUseCase
import com.passbolt.mobile.android.domain.accounts.usecase.SaveSelectedAccountUseCase
import com.passbolt.mobile.android.domain.accounts.usecase.SaveServerFingerprintUseCase
import com.passbolt.mobile.android.domain.auth.usecase.GetPassphraseUseCase
import com.passbolt.mobile.android.domain.auth.usecase.SaveMfaTokenUseCase
import com.passbolt.mobile.android.domain.auth.usecase.SaveSessionUseCase
import com.passbolt.mobile.android.domain.inappreview.usecase.InAppReviewInteractor
import com.passbolt.mobile.android.domain.preferences.usecase.GetGlobalPreferencesUseCase
import com.passbolt.mobile.android.domain.privatekey.usecase.GetPrivateKeyUseCase
import com.passbolt.mobile.android.encryptedstorage.biometric.BiometricCipher
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.AcceptChangedServerFingerprint
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.AccessLogs
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.AuthenticateUsingBiometry
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.BiometricAuthenticationError
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.BiometricAuthenticationSuccess
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.ChooseOtherMfaProvider
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.ConfirmSetupLeave
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.ConnectToExistingAccount
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.DismissConfirmSetupLeave
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.DismissHelpMenu
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.DismissNoAccountExplanation
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.DismissServerNotReachable
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.ForgotPassword
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.GoBack
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.GrantLocalNetworkPermission
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.LocalNetworkPermissionResolved
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.MfaClosed
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.MfaSucceeded
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.OpenHelpMenu
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.PassphraseInputChanged
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.RejectChangedServerFingerprint
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.Retry
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.RootedDeviceAcknowledged
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.SignIn
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.SignOut
import com.passbolt.mobile.android.feature.authentication.auth.AuthIntent.SkipLocalNetworkPermission
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.AuthSuccess
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.FinishAffinity
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.HideKeyboard
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.LaunchBiometricPrompt
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.NavigateBack
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.NavigateToAccountList
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.NavigateToAppSettings
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.NavigateToLogs
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.NavigateToMfa
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.RequestLocalNetworkPermission
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.ShowErrorSnackbar
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.AUTHENTICATION_ERROR
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.BIOMETRIC_CHANGED
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.BIOMETRIC_DECRYPT_ERROR
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.BIOMETRIC_LOCKOUT
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.BIOMETRIC_LOCKOUT_PERMANENT
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.BIOMETRIC_NO_CRYPTO_CIPHER
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.CHALLENGE_DOMAIN_MISMATCH
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.CHALLENGE_INVALID_SIGNATURE
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.CHALLENGE_TOKEN_EXPIRED
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.CHALLENGE_VERIFICATION_FAILURE
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.CHALLENGE_VERIFY_TOKEN_MISMATCH
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.CONNECTION_FAILURE
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.DECRYPTION_ERROR
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.GENERIC
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.SERVER_SIGNATURE_INVALID
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.TIME_OUT_OF_SYNC
import com.passbolt.mobile.android.feature.authentication.auth.AuthSideEffect.SnackbarErrorType.WRONG_PASSPHRASE
import com.passbolt.mobile.android.feature.authentication.auth.challenge.MfaStatus
import com.passbolt.mobile.android.feature.authentication.auth.challenge.MfaStatusProvider
import com.passbolt.mobile.android.feature.authentication.auth.challenge.MfaStatusProvider.MfaState
import com.passbolt.mobile.android.feature.authentication.auth.usecase.BiometryInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetAndVerifyServerKeysAndTimeInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetAndVerifyServerKeysAndTimeInteractor.Error.Generic
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetAndVerifyServerKeysAndTimeInteractor.Error.IncorrectServerFingerprint
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetAndVerifyServerKeysAndTimeInteractor.Error.ServerNotReachable
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetAndVerifyServerKeysAndTimeInteractor.Error.TimeIsOutOfSync
import com.passbolt.mobile.android.feature.authentication.auth.usecase.LocalNetworkPermissionInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.PostSignInActionsInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.PostSignInActionsInteractor.Error.ConfigurationFetchError
import com.passbolt.mobile.android.feature.authentication.auth.usecase.RefreshSessionUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.ServerKeysWarmup
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.AccountDoesNotExist
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.ChallengeDecryptionError
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.ChallengeVerificationError
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.ChallengeVerificationError.Type.DOMAIN_MISMATCH
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.ChallengeVerificationError.Type.FAILURE
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.ChallengeVerificationError.Type.INVALID_SIGNATURE
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.ChallengeVerificationError.Type.TOKEN_EXPIRED
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.ChallengeVerificationError.Type.VERIFY_TOKEN_MISMATCH
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.IncorrectPassphrase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.NoNetwork
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.ServerSignatureInvalid
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.SignInFailure
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignOutUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.VerifyPassphraseUseCase
import com.passbolt.mobile.android.feature.authentication.mfa.MfaDialogState.Duo
import com.passbolt.mobile.android.feature.authentication.mfa.MfaDialogState.Totp
import com.passbolt.mobile.android.feature.authentication.mfa.MfaDialogState.UnknownProvider
import com.passbolt.mobile.android.feature.authentication.mfa.MfaDialogState.Webauthn
import com.passbolt.mobile.android.feature.authentication.mfa.MfaDialogState.Yubikey
import com.passbolt.mobile.android.mappers.AccountModelMapper
import com.passbolt.mobile.android.ui.BiometricAuthError
import timber.log.Timber
import javax.crypto.Cipher
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetAndVerifyServerKeysAndTimeInteractor.Error.NoNetwork as ServerKeysNoNetwork
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor.Error.ServerNotReachable as SignInServerNotReachable

@Suppress("LongParameterList", "TooManyFunctions")
class AuthViewModel(
    private val authConfig: AuthConfig,
    private val userId: String,
    private val appContext: AppContext,
    private val getAccountDataUseCase: GetAccountDataUseCase,
    private val getPrivateKeyUseCase: GetPrivateKeyUseCase,
    private val verifyPassphraseUseCase: VerifyPassphraseUseCase,
    private val biometricCipher: BiometricCipher,
    private val getPassphraseUseCase: GetPassphraseUseCase,
    private val passphraseMemoryCache: PassphraseMemoryCache,
    private val rootDetector: RootDetector,
    private val biometryInteractor: BiometryInteractor,
    private val getGlobalPreferencesUseCase: GetGlobalPreferencesUseCase,
    private val runtimeAuthenticatedFlag: RuntimeAuthenticatedFlag,
    private val saveSessionUseCase: SaveSessionUseCase,
    private val saveMfaTokenUseCase: SaveMfaTokenUseCase,
    private val saveSelectedAccountUseCase: SaveSelectedAccountUseCase,
    private val authenticatedAccountFlow: AuthenticatedAccountFlow,
    private val signOutUseCase: SignOutUseCase,
    private val saveServerFingerprintUseCase: SaveServerFingerprintUseCase,
    private val mfaStatusProvider: MfaStatusProvider,
    private val getAndVerifyServerKeysInteractor: GetAndVerifyServerKeysAndTimeInteractor,
    private val signInVerifyInteractor: SignInVerifyInteractor,
    private val inAppReviewInteractor: InAppReviewInteractor,
    private val signInIdlingResource: SignInIdlingResource,
    private val postSignInActionsInteractor: PostSignInActionsInteractor,
    private val refreshSessionUseCase: RefreshSessionUseCase,
    private val mfaProvidersHandler: MfaProvidersHandler,
    private val serverKeysWarmup: ServerKeysWarmup,
    private val localNetworkPermissionInteractor: LocalNetworkPermissionInteractor,
) : SideEffectViewModel<AuthState, AuthSideEffect>(
        AuthState(
            authReason = mapAuthReason(authConfig),
            canShowLeaveConfirmation = authConfig is Setup,
        ),
    ) {
    private var loginState: LoginState? = null

    /**
     * Operational passphrase.
     * Typed bytes are mirrored into [AuthState.passphrase] as a display String;
     * biometric-decrypted bytes are kept here but NOT mirrored into state,
     * so the visibility toggle can't reveal a value the user never typed.
     */
    private var passphrase: ByteArray = ByteArray(0)

    private val isServerContactExpected: Boolean
        get() = authConfig !is RefreshPassphrase && authConfig !is Mfa

    private var isAuthenticationStarted = false

    init {
        launch {
            val account = getAccountDataUseCase.execute(UserIdInput(userId))
            showAccountData(account)
            if (isServerContactExpected && localNetworkPermissionInteractor.shouldAskForPermission(account.url)) {
                Timber.d("Local network permission is required to reach the server; asking before authentication")
                updateViewState { copy(showLocalNetworkPermissionDialog = true) }
            } else {
                startAuthentication()
            }
        }
    }

    private fun requestLocalNetworkPermission() {
        updateViewState { copy(showLocalNetworkPermissionDialog = false, showServerNotReachable = false) }
        emitSideEffect(RequestLocalNetworkPermission)
    }

    private fun skipLocalNetworkPermission() {
        updateViewState { copy(showLocalNetworkPermissionDialog = false) }
        localNetworkPermissionInteractor.permissionSkipped()
        startAuthentication()
    }

    private fun localNetworkPermissionResolved(intent: LocalNetworkPermissionResolved) {
        localNetworkPermissionInteractor.permissionResolved(intent.granted)
        when {
            !isAuthenticationStarted -> startAuthentication()
            intent.granted -> warmUpServerKeysIfNeeded()
            !intent.canAskAgain -> emitSideEffect(NavigateToAppSettings)
        }
    }

    private fun startAuthentication() {
        isAuthenticationStarted = true
        checkRootAndBiometry()
        warmUpServerKeysIfNeeded()
    }

    private fun warmUpServerKeysIfNeeded() {
        if (isServerContactExpected) {
            serverKeysWarmup.warmUp(userId)
        }
    }

    override fun onCleared() {
        super.onCleared()
        passphrase.erase()
    }

    @Suppress("CyclomaticComplexMethod")
    fun onIntent(intent: AuthIntent) {
        when (intent) {
            is SignIn -> signIn()
            is PassphraseInputChanged -> passphraseInputChanged(intent.passphrase)
            is AuthenticateUsingBiometry -> authenticateUsingBiometry()
            is BiometricAuthenticationSuccess -> biometricAuthenticationSuccess(intent.cipher)
            is BiometricAuthenticationError -> biometricAuthenticationError(intent.error)
            is ForgotPassword -> updateViewState { copy(showForgotPasswordDialog = true) }
            is GoBack -> goBack()
            is ConfirmSetupLeave -> {
                updateViewState { copy(showLeaveConfirmationDialog = false) }
                emitSideEffect(NavigateBack)
            }
            is OpenHelpMenu -> updateViewState { copy(showHelpMenu = true) }
            is DismissHelpMenu -> updateViewState { copy(showHelpMenu = false) }
            is AccessLogs -> {
                updateViewState { copy(showHelpMenu = false) }
                emitSideEffect(NavigateToLogs)
            }
            is ConnectToExistingAccount -> {
                updateViewState { copy(showAccountDoesNotExist = false) }
                emitSideEffect(NavigateToAccountList)
            }
            is RootedDeviceAcknowledged -> {
                updateViewState { copy(showDeviceRooted = false) }
                handleBiometry()
            }
            is AcceptChangedServerFingerprint -> acceptChangedServerFingerprint(intent.fingerprint)
            is MfaSucceeded -> mfaSucceeded(intent.mfaHeader)
            is ChooseOtherMfaProvider -> chooseOtherMfaProvider(intent.bearer, intent.currentProvider)
            is MfaClosed -> emitSideEffect(NavigateBack)
            is Retry -> retry()
            is SignOut -> signOut()
            is DismissNoAccountExplanation -> updateViewState { copy(showForgotPasswordDialog = false) }
            is DismissServerNotReachable -> updateViewState { copy(showServerNotReachable = false) }
            is DismissConfirmSetupLeave -> updateViewState { copy(showLeaveConfirmationDialog = false) }
            is RejectChangedServerFingerprint -> {
                updateViewState { copy(showServerFingerprintChanged = false) }
                emitSideEffect(FinishAffinity)
            }
            is GrantLocalNetworkPermission -> requestLocalNetworkPermission()
            is SkipLocalNetworkPermission -> skipLocalNetworkPermission()
            is LocalNetworkPermissionResolved -> localNetworkPermissionResolved(intent)
        }
    }

    private fun showAccountData(account: GetAccountDataUseCase.Output) {
        updateViewState {
            copy(
                accountData =
                    AuthState.AccountData(
                        label =
                            account.label ?: AccountModelMapper.defaultLabel(
                                account.firstName,
                                account.lastName,
                            ),
                        domain = account.url,
                        email = account.email,
                        avatarUrl = account.avatarUrl,
                    ),
            )
        }
    }

    private fun checkRootAndBiometry() {
        if (!getGlobalPreferencesUseCase.execute(Unit).isHideRootDialogEnabled && rootDetector.isDeviceRooted()) {
            updateViewState { copy(showDeviceRooted = true) }
        } else {
            handleBiometry()
        }
    }

    private fun handleBiometry() {
        biometryInteractor.onBiometryReady(userId) {
            updateViewState { copy(showBiometricButton = true) }
            tryShowBiometricPrompt()
        }
    }

    private fun tryShowBiometricPrompt() {
        try {
            val cipher = biometricCipher.getBiometricDecryptCipher(userId)
            emitSideEffect(LaunchBiometricPrompt(cipher, viewState.value.authReason))
        } catch (exception: KeyPermanentlyInvalidatedException) {
            Timber.e(exception, "Biometric key has been invalidated")
            biometryInteractor.disableBiometry()
            updateViewState { copy(showBiometricButton = false) }
            emitSideEffect(ShowErrorSnackbar(BIOMETRIC_CHANGED))
        } catch (exception: Exception) {
            Timber.e(exception, "Exception during getting biometric cipher")
            emitSideEffect(ShowErrorSnackbar(GENERIC))
        }
    }

    private fun passphraseInputChanged(newPassphrase: ByteArray) {
        passphrase.erase()
        passphrase = newPassphrase
        updateViewState {
            copy(
                passphrase = String(newPassphrase, Charsets.UTF_8),
                isAuthButtonEnabled = newPassphrase.isNotEmpty(),
            )
        }
    }

    private fun signIn() {
        emitSideEffect(HideKeyboard)
        validatePassphrase(passphrase)
    }

    private fun validatePassphrase(typedPassphrase: ByteArray) {
        val passphrase = typedPassphrase.copyOf()
        launch {
            try {
                val privateKey =
                    requireNotNull(getPrivateKeyUseCase.execute(UserIdInput(userId)).privateKey) {
                        "Unable to restore private key."
                    }.armoredKey
                val isPassphraseCorrect =
                    verifyPassphraseUseCase.execute(VerifyPassphraseUseCase.Input(privateKey, passphrase)).isCorrect
                if (isPassphraseCorrect) {
                    passphraseMemoryCache.set(passphrase)
                    onPassphraseVerified(passphrase)
                } else {
                    emitSideEffect(ShowErrorSnackbar(WRONG_PASSPHRASE))
                }
            } finally {
                passphrase.erase()
            }
        }
    }

    private fun onPassphraseVerified(passphrase: ByteArray) {
        when (authConfig) {
            is Startup,
            is Setup,
            is ManageAccount,
            is AuthConfig.SignIn,
            -> performSignIn(passphrase)
            is RefreshPassphrase,
            is Mfa,
            -> {
                runtimeAuthenticatedFlag.isAuthenticated = true
                emitSideEffect(AuthSuccess(authConfig, appContext))
            }
            is AuthConfig.RefreshSession -> performRefreshSession(passphrase)
        }
    }

    private fun performRefreshSession(verifiedPassphrase: ByteArray) {
        val passphrase = verifiedPassphrase.copyOf()
        updateViewState { copy(showProgress = true) }
        signInIdlingResource.setIdle(false)
        launch {
            try {
                val refreshSessionResult = refreshSessionUseCase.execute(Unit)
                updateViewState { copy(showProgress = false) }
                signInIdlingResource.setIdle(true)
                when (refreshSessionResult) {
                    is RefreshSessionUseCase.Output.Success -> {
                        runtimeAuthenticatedFlag.isAuthenticated = true
                        emitSideEffect(AuthSuccess(authConfig, appContext))
                    }
                    is RefreshSessionUseCase.Output.Failure -> {
                        performFullSignIn(passphrase)
                    }
                }
            } finally {
                passphrase.erase()
            }
        }
    }

    private fun performSignIn(passphrase: ByteArray) {
        if (authConfig is AuthConfig.RefreshSession) {
            performRefreshSession(passphrase)
        } else {
            performFullSignIn(passphrase)
        }
    }

    @Suppress("LongMethod")
    private fun performFullSignIn(verifiedPassphrase: ByteArray) {
        val passphrase = verifiedPassphrase.copyOf()
        signInIdlingResource.setIdle(false)
        updateViewState { copy(showProgress = true) }
        launch {
            try {
                getAndVerifyServerKeysInteractor.getAndVerifyServerKeys(
                    userId,
                    onError = {
                        updateViewState { copy(showProgress = false) }
                        when (it) {
                            is Generic -> {
                                emitSideEffect(ShowErrorSnackbar(GENERIC))
                            }
                            is IncorrectServerFingerprint -> {
                                updateViewState {
                                    copy(
                                        showServerFingerprintChanged = true,
                                        serverFingerprintChangedFingerprint = it.fingerprint,
                                    )
                                }
                            }
                            is ServerNotReachable -> showServerNotReachable(it.serverUrl)
                            is ServerKeysNoNetwork -> handleNoNetwork()
                            is TimeIsOutOfSync -> {
                                emitSideEffect(ShowErrorSnackbar(TIME_OUT_OF_SYNC))
                            }
                        }
                    },
                ) {
                    signIn(passphrase, it.pgpKey, it.rsaKey, it.pgpKeyFingerprint)
                }
            } finally {
                passphrase.erase()
            }
        }
    }

    private suspend fun signIn(
        passphrase: ByteArray,
        serverPublicKey: String,
        rsaKey: String,
        fingerprint: String,
    ) {
        signInVerifyInteractor.signInVerify(
            serverPublicKey,
            passphrase,
            userId,
            rsaKey,
            onError = { handleSignInError(it, passphrase) },
        ) {
            loginState =
                LoginState(
                    accessToken = it.accessToken,
                    refreshToken = it.refreshToken,
                    fingerprint = fingerprint,
                    mfaToken = it.mfaToken,
                )
            Timber.d("Checking MFA status")
            mfaStatusProvider.setState(
                MfaState(
                    challengeResponseDto = it.challengeResponseDto,
                    newMfaToken = it.mfaToken,
                    currentMfaToken = it.currentMfaToken,
                ),
            )
            when (mfaStatusProvider.provideMfaStatus()) {
                MfaStatus.NOT_REQUIRED -> {
                    Timber.d("MFA not required")
                    signInSuccess()
                }
                MfaStatus.REQUIRED -> {
                    Timber.d("MFA required")
                    mfaRequired(it.accessToken, it.challengeResponseDto.mfaProviders)
                }
            }
        }
    }

    private fun handleSignInError(
        error: SignInVerifyInteractor.Error,
        passphrase: ByteArray,
    ) {
        passphrase.erase()
        updateViewState { copy(showProgress = false) }
        signInIdlingResource.setIdle(true)
        when (error) {
            is AccountDoesNotExist ->
                updateViewState {
                    copy(
                        showAccountDoesNotExist = true,
                        accountDoesNotExistLabel = error.label,
                        accountDoesNotExistEmail = error.email,
                        accountDoesNotExistUrl = error.serverUrl,
                    )
                }
            is ChallengeDecryptionError -> emitSideEffect(ShowErrorSnackbar(DECRYPTION_ERROR, error.message))
            ServerSignatureInvalid -> emitSideEffect(ShowErrorSnackbar(SERVER_SIGNATURE_INVALID))
            is ChallengeVerificationError -> handleChallengeVerificationError(error.type)
            is NoNetwork -> handleNoNetwork()
            is SignInServerNotReachable -> showServerNotReachable(error.serverUrl)
            is IncorrectPassphrase -> emitSideEffect(ShowErrorSnackbar(WRONG_PASSPHRASE))
            is SignInFailure -> emitSideEffect(ShowErrorSnackbar(AUTHENTICATION_ERROR, error.message))
        }
    }

    private fun showServerNotReachable(serverUrl: String) {
        updateViewState {
            copy(
                showServerNotReachable = true,
                serverNotReachableDomain = serverUrl,
                canGrantLocalNetworkPermission = localNetworkPermissionInteractor.isPermissionMissing,
            )
        }
    }

    private fun handleNoNetwork() {
        if (localNetworkPermissionInteractor.isPermissionMissing) {
            Timber.d("No network while the local network permission is missing; offering to grant it")
            showServerNotReachable(viewState.value.accountData.domain)
        } else {
            emitSideEffect(ShowErrorSnackbar(CONNECTION_FAILURE))
        }
    }

    private fun handleChallengeVerificationError(type: ChallengeVerificationError.Type) {
        when (type) {
            TOKEN_EXPIRED -> emitSideEffect(ShowErrorSnackbar(CHALLENGE_TOKEN_EXPIRED))
            INVALID_SIGNATURE -> emitSideEffect(ShowErrorSnackbar(CHALLENGE_INVALID_SIGNATURE))
            VERIFY_TOKEN_MISMATCH -> emitSideEffect(ShowErrorSnackbar(CHALLENGE_VERIFY_TOKEN_MISMATCH))
            DOMAIN_MISMATCH -> emitSideEffect(ShowErrorSnackbar(CHALLENGE_DOMAIN_MISMATCH))
            FAILURE -> emitSideEffect(ShowErrorSnackbar(CHALLENGE_VERIFICATION_FAILURE))
        }
    }

    private fun signInSuccess(updateSession: Boolean = true) {
        Timber.d("Authentication success")
        runtimeAuthenticatedFlag.isAuthenticated = true
        passphraseMemoryCache.set(passphrase)
        val currentLoginState = requireNotNull(loginState)
        if (updateSession) {
            saveSessionUseCase.execute(
                SaveSessionUseCase.Input(
                    userId = userId,
                    accessToken = currentLoginState.accessToken,
                    refreshToken = currentLoginState.refreshToken,
                ),
            )
            currentLoginState.mfaToken?.let {
                saveMfaTokenUseCase.execute(SaveMfaTokenUseCase.Input(userId, it))
            }
        }
        saveServerFingerprintUseCase.execute(
            SaveServerFingerprintUseCase.Input(userId, currentLoginState.fingerprint),
        )
        saveSelectedAccountUseCase.execute(UserIdInput(userId))
        authenticatedAccountFlow.notifyAccountAuthenticated(userId)
        Timber.d("Increasing sign in count")
        inAppReviewInteractor.processSuccessfulSignIn()
        loginState = null
        updateViewState { copy(showProgress = true) }
        launchPostSignInActions()
    }

    private fun launchPostSignInActions() {
        launch {
            postSignInActionsInteractor.launchPostSignInActions(
                onError = {
                    updateViewState { copy(showProgress = false) }
                    signInIdlingResource.setIdle(true)
                    when (it) {
                        ConfigurationFetchError -> updateViewState { copy(showFetchFeatureFlagsError = true) }
                    }
                },
            ) {
                updateViewState { copy(showProgress = false) }
                emitSideEffect(AuthSuccess(authConfig, appContext))
                signInIdlingResource.setIdle(true)
            }
        }
    }

    private fun authenticateUsingBiometry() {
        tryShowBiometricPrompt()
    }

    private fun biometricAuthenticationSuccess(authenticatedCipher: Cipher?) {
        authenticatedCipher?.let {
            val potentialPassphrase =
                decryptPassphraseWithBiometricCipher(authenticatedCipher)
                    ?: run {
                        emitSideEffect(ShowErrorSnackbar(BIOMETRIC_DECRYPT_ERROR))
                        return
                    }
            if (potentialPassphrase is Passphrase) {
                try {
                    passphraseMemoryCache.set(potentialPassphrase.passphrase)
                    passphrase.erase()
                    passphrase = potentialPassphrase.passphrase.copyOf()
                    updateViewState { copy(passphrase = "", isAuthButtonEnabled = false) }
                    when (authConfig) {
                        is RefreshPassphrase,
                        is Mfa,
                        -> {
                            runtimeAuthenticatedFlag.isAuthenticated = true
                            emitSideEffect(AuthSuccess(authConfig, appContext))
                        }
                        else -> performSignIn(passphrase)
                    }
                } finally {
                    potentialPassphrase.passphrase.erase()
                }
            } else {
                emitSideEffect(ShowErrorSnackbar(GENERIC))
            }
        }
    }

    private fun decryptPassphraseWithBiometricCipher(authenticatedCipher: Cipher): PotentialPassphrase? =
        try {
            getPassphraseUseCase
                .execute(GetPassphraseUseCase.Input(userId, authenticatedCipher))
                .potentialPassphrase
        } catch (e: Exception) {
            Timber.e(e, "Error decrypting passphrase with biometric cipher")
            null
        }

    private fun biometricAuthenticationError(error: BiometricAuthError) {
        val errorType =
            when (error) {
                BiometricAuthError.ERROR_LOCKOUT -> BIOMETRIC_LOCKOUT
                BiometricAuthError.ERROR_LOCKOUT_PERMANENT -> BIOMETRIC_LOCKOUT_PERMANENT
                BiometricAuthError.NO_CRYPTO_CIPHER -> BIOMETRIC_NO_CRYPTO_CIPHER
                BiometricAuthError.GENERIC -> BIOMETRIC_DECRYPT_ERROR
            }
        emitSideEffect(ShowErrorSnackbar(errorType))
    }

    private fun goBack() {
        if (viewState.value.canShowLeaveConfirmation) {
            updateViewState { copy(showLeaveConfirmationDialog = true) }
        } else {
            emitSideEffect(NavigateBack)
        }
    }

    private fun acceptChangedServerFingerprint(fingerprint: String) {
        updateViewState { copy(showServerFingerprintChanged = false) }
        when (authConfig) {
            is Startup,
            is Setup,
            is ManageAccount,
            is AuthConfig.SignIn,
            is AuthConfig.RefreshSession,
            ->
                saveServerFingerprintUseCase.execute(
                    SaveServerFingerprintUseCase.Input(userId, fingerprint),
                )
            else -> { // not used for passphrase-only modes
            }
        }
    }

    private fun mfaSucceeded(mfaHeader: String?) {
        Timber.d("MFA succeeded")
        when (authConfig) {
            is RefreshPassphrase,
            is Mfa,
            -> {
                mfaHeader?.let {
                    saveMfaTokenUseCase.execute(SaveMfaTokenUseCase.Input(userId, it))
                }
                runtimeAuthenticatedFlag.isAuthenticated = true
                emitSideEffect(AuthSuccess(authConfig, appContext))
            }
            else -> {
                mfaHeader?.let {
                    loginState?.mfaToken = it
                }
                signInSuccess(mfaHeader != null)
            }
        }
    }

    private fun mfaRequired(
        jwtToken: String,
        mfaProviders: List<String>?,
    ) {
        mfaProvidersHandler.setProviders(
            mfaProviders.orEmpty().map {
                MfaProvider.parse(it)
            },
        )
        val hasMultiple = mfaProvidersHandler.hasMultipleProviders()
        val mfaState =
            when (val provider = mfaProvidersHandler.firstMfaProvider()) {
                YUBIKEY -> Yubikey(jwtToken, hasMultiple)
                TOTP -> Totp(jwtToken, hasMultiple)
                DUO -> Duo(jwtToken, hasMultiple)
                WEBAUTHN -> Webauthn(userId, jwtToken, hasMultiple)
                else -> {
                    Timber.e("Unknown provider: $provider")
                    UnknownProvider
                }
            }
        updateViewState { copy(showProgress = false) }
        emitSideEffect(NavigateToMfa(mfaState))
    }

    private fun chooseOtherMfaProvider(
        bearer: String?,
        currentProvider: MfaProvider,
    ) {
        val hasMultiple = mfaProvidersHandler.hasMultipleProviders()
        val mfaState =
            when (mfaProvidersHandler.nextMfaProvider(currentProvider)) {
                YUBIKEY -> Yubikey(bearer, hasMultiple)
                TOTP -> Totp(bearer, hasMultiple)
                DUO -> Duo(bearer, hasMultiple)
                WEBAUTHN -> Webauthn(userId, bearer, hasMultiple)
                null -> UnknownProvider
            }
        emitSideEffect(NavigateToMfa(mfaState))
    }

    private fun retry() {
        updateViewState { copy(showFetchFeatureFlagsError = false) }
        passphraseMemoryCache.usePassphraseCopy(
            onPassphraseNotPresent = {},
        ) { passphrase ->
            performSignIn(passphrase)
        }
    }

    private fun signOut() {
        updateViewState { copy(showFetchFeatureFlagsError = false, showProgress = true) }
        launch {
            signOutUseCase.execute(Unit)
            updateViewState { copy(showProgress = false) }
            emitSideEffect(NavigateBack)
        }
    }

    private class LoginState(
        val accessToken: String,
        val refreshToken: String,
        val fingerprint: String,
        var mfaToken: String? = null,
    )

    companion object {
        fun mapAuthReason(authConfig: AuthConfig): AuthState.RefreshAuthReason? =
            when (authConfig) {
                is RefreshPassphrase -> AuthState.RefreshAuthReason.PASSPHRASE
                is AuthConfig.SignIn -> AuthState.RefreshAuthReason.SESSION
                else -> null
            }
    }
}
