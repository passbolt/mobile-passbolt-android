package com.passbolt.mobile.android.feature.authentication.auth

import com.passbolt.mobile.android.core.idlingresource.SignInIdlingResource
import com.passbolt.mobile.android.core.mvp.authentication.MfaProvidersHandler
import com.passbolt.mobile.android.feature.authentication.auth.challenge.ChallengeDecryptor
import com.passbolt.mobile.android.feature.authentication.auth.challenge.ChallengeProvider
import com.passbolt.mobile.android.feature.authentication.auth.challenge.ChallengeVerifier
import com.passbolt.mobile.android.feature.authentication.auth.challenge.DomainComparator
import com.passbolt.mobile.android.feature.authentication.auth.challenge.MfaStatusProvider
import com.passbolt.mobile.android.feature.authentication.auth.challenge.TrailingSlashDomainComparator
import com.passbolt.mobile.android.feature.authentication.auth.usecase.BiometryInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetAndVerifyServerKeysAndTimeInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GetSessionExpiryUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.GopenPgpTimeUpdater
import com.passbolt.mobile.android.feature.authentication.auth.usecase.LocalNetworkPermissionInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.PostSignInActionsInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.RefreshSessionUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.RemoveAllAccountDataUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.ServerKeysWarmup
import com.passbolt.mobile.android.feature.authentication.auth.usecase.ServerKeysWarmupCache
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SessionRefreshLock
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignInVerifyInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SignOutUseCase
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SystemPromptCipherHolder
import com.passbolt.mobile.android.feature.authentication.auth.usecase.VerifyPassphraseUseCase
import com.passbolt.mobile.android.feature.authentication.session.BackendSessionResolver
import org.koin.core.module.Module
import org.koin.core.module.dsl.factoryOf
import org.koin.core.module.dsl.singleOf
import org.koin.core.module.dsl.viewModel
import org.koin.dsl.bind

@Suppress("LongMethod")
fun Module.authModule() {
    viewModel { params ->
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

    factoryOf(::MfaStatusProvider)
    factoryOf(::MfaProvidersHandler)
    factoryOf(::LocalNetworkPermissionInteractor)

    singleOf(::SignInUseCase)
    singleOf(::ChallengeProvider)
    singleOf(::ChallengeDecryptor)
    singleOf(::TrailingSlashDomainComparator) bind DomainComparator::class
    singleOf(::ChallengeVerifier)
    singleOf(::VerifyPassphraseUseCase)
    singleOf(::ServerKeysWarmupCache) bind ServerKeysWarmup::class
    singleOf(::GetAndVerifyServerKeysAndTimeInteractor)
    singleOf(::SignInVerifyInteractor)
    singleOf(::GopenPgpTimeUpdater)
    singleOf(::PostSignInActionsInteractor)
    singleOf(::RefreshSessionUseCase)
    singleOf(::SessionRefreshLock)
    singleOf(::SystemPromptCipherHolder)
    singleOf(::SignOutUseCase)
    singleOf(::BiometryInteractor)
    singleOf(::SignInIdlingResource)
    singleOf(::GetSessionExpiryUseCase)
    singleOf(::BackendSessionResolver)
    singleOf(::RemoveAllAccountDataUseCase)
}
