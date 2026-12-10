/**
 * Passbolt - Open source password manager for teams
 * Copyright (c) 2021 Passbolt SA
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

package com.passbolt.mobile.android.feature.settings.screen.appsettings

import android.security.keystore.KeyPermanentlyInvalidatedException
import com.passbolt.mobile.android.common.BiometricInformationProvider
import com.passbolt.mobile.android.common.autofill.DetectAutofillConflict
import com.passbolt.mobile.android.common.usecase.UserIdInput
import com.passbolt.mobile.android.core.compose.SideEffectViewModel
import com.passbolt.mobile.android.core.passphrasememorycache.PassphraseMemoryCache
import com.passbolt.mobile.android.core.passphrasememorycache.usePassphraseCopy
import com.passbolt.mobile.android.domain.accounts.usecase.GetSelectedAccountUseCase
import com.passbolt.mobile.android.domain.auth.usecase.CheckIfPassphraseFileExistsUseCase
import com.passbolt.mobile.android.domain.auth.usecase.RemovePassphraseUseCase
import com.passbolt.mobile.android.domain.auth.usecase.SavePassphraseUseCase
import com.passbolt.mobile.android.domain.biometrickey.model.BiometricKey
import com.passbolt.mobile.android.domain.biometrickey.usecase.SaveBiometricKeyUseCase
import com.passbolt.mobile.android.encryptedstorage.biometric.BiometricCipher
import com.passbolt.mobile.android.feature.authentication.auth.usecase.BiometryInteractor
import com.passbolt.mobile.android.feature.authentication.auth.usecase.SystemPromptCipherHolder
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.CancelConfigureBiometric
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.CancelConfirmKeyChange
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.CancelDisableBiometric
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.CanceledBiometricAuth
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.ConfigureBiometric
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.ConfirmDisableBiometric
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.ConfirmKeyChangeClick
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.ErroredBiometricAuth
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.FinalizedBiometricAuth
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.GoBack
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.GoToAutofill
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.GoToDefaultFilter
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.GoToExpertSettings
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.Initialize
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.RefreshedPassphrase
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.ShowBiometryError
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsIntent.ToggleBiometric
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsSideEffect.LaunchBiometricPrompt
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsSideEffect.NavigateToAutofill
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsSideEffect.NavigateToDefaultFilter
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsSideEffect.NavigateToExpertSettings
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsSideEffect.NavigateToGetPassphrase
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsSideEffect.NavigateToSystemSettings
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsSideEffect.NavigateUp
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsSideEffect.SnackbarKind.AUTHENTICAION_ERROR
import com.passbolt.mobile.android.feature.settings.screen.appsettings.AppSettingsSideEffect.SnackbarKind.BIOMETRY_ERROR
import com.passbolt.mobile.android.ui.BiometricAuthError
import timber.log.Timber
import javax.crypto.Cipher

internal class AppSettingsViewModel(
    private val checkIfPassphraseExistsUseCase: CheckIfPassphraseFileExistsUseCase,
    private val getSelectedAccountUseCase: GetSelectedAccountUseCase,
    private val biometricInformationProvider: BiometricInformationProvider,
    private val passphraseMemoryCache: PassphraseMemoryCache,
    private val removePassphraseUseCase: RemovePassphraseUseCase,
    private val biometricCipher: BiometricCipher,
    private val biometryInteractor: BiometryInteractor,
    private val savePassphraseUseCase: SavePassphraseUseCase,
    private val saveBiometricKeyUseCase: SaveBiometricKeyUseCase,
    private val detectAutofillConflict: DetectAutofillConflict,
    private val systemPromptCipherHolder: SystemPromptCipherHolder,
) : SideEffectViewModel<AppSettingsState, AppSettingsSideEffect>(AppSettingsState()) {
    init {
        loadInitialValues()
    }

    @Suppress("CyclomaticComplexMethod")
    fun onIntent(intent: AppSettingsIntent) {
        when (intent) {
            Initialize -> initialize()
            GoBack -> emitSideEffect(NavigateUp)
            GoToAutofill -> emitSideEffect(NavigateToAutofill)
            GoToDefaultFilter -> emitSideEffect(NavigateToDefaultFilter)
            GoToExpertSettings -> emitSideEffect(NavigateToExpertSettings)
            ToggleBiometric -> toggleBiometric()
            CancelDisableBiometric -> updateViewState { copy(isDisableBiometricDialogVisible = false) }
            ConfirmDisableBiometric -> disableBiometric()
            CancelConfigureBiometric -> updateViewState { copy(isConfigureBiometricDialogVisible = false) }
            ConfigureBiometric -> {
                updateViewState { copy(isConfigureBiometricDialogVisible = false) }
                emitSideEffect(NavigateToSystemSettings)
            }
            RefreshedPassphrase -> authenticateUsingBiometryPrompt()
            CanceledBiometricAuth -> {}
            is ErroredBiometricAuth -> biometricAuthError(intent.error)
            is FinalizedBiometricAuth -> finalizedBiometricAuth(intent.cipher)
            is ShowBiometryError -> biometryShowError(intent.exception)
            CancelConfirmKeyChange -> updateViewState { copy(isKeyChangesDialogDetectedVisible = false) }
            ConfirmKeyChangeClick -> {
                updateViewState { copy(isKeyChangesDialogDetectedVisible = false) }
                emitSideEffect(NavigateToGetPassphrase)
            }
        }
    }

    private fun initialize() {
        val isAutofillConflictDetected = detectAutofillConflict()

        updateViewState {
            copy(
                isAutofillConflictDetected = isAutofillConflictDetected,
            )
        }
    }

    private fun biometryShowError(exception: Exception) {
        Timber.e(exception)
        emitSideEffect(
            AppSettingsSideEffect.ShowErrorSnackbar(
                snackbarKind = BIOMETRY_ERROR,
                exception.message,
            ),
        )
    }

    private fun invalidateBiometricKey(exception: KeyPermanentlyInvalidatedException) {
        Timber.e(exception)
        biometryInteractor.disableBiometry()
        updateViewState { copy(isKeyChangesDialogDetectedVisible = true) }
    }

    private fun biometricAuthError(error: BiometricAuthError) {
        Timber.e("Biometric authentication error: ${error.name}")
        emitSideEffect(
            AppSettingsSideEffect.ShowErrorSnackbar(
                snackbarKind = AUTHENTICAION_ERROR,
                error.name,
            ),
        )
    }

    private fun finalizedBiometricAuth(authenticatedCipher: Cipher?) {
        if (authenticatedCipher == null) {
            Timber.e("Error during turning biometrics on. Authenticated cipher is missing.")
            return
        }
        passphraseMemoryCache.usePassphraseCopy(
            onPassphraseNotPresent = { Timber.e("Error during turing biometrics on. Passphrase not in cache after auth.") },
        ) { passphrase ->
            savePassphraseUseCase.execute(
                SavePassphraseUseCase.Input(
                    passphrase,
                    authenticatedCipher,
                ),
            )
            saveBiometricKeyUseCase.execute(SaveBiometricKeyUseCase.Input(BiometricKey(authenticatedCipher.iv)))
            updateViewState { copy(isBiometricEnabled = true) }
        }
    }

    private fun loadInitialValues() {
        val passphraseFileExists =
            checkIfPassphraseExistsUseCase
                .execute(
                    UserIdInput(requireNotNull(getSelectedAccountUseCase.execute(Unit).selectedAccount)),
                ).passphraseFileExists

        updateViewState {
            copy(
                isBiometricEnabled = passphraseFileExists,
            )
        }
    }

    private fun toggleBiometric() {
        val isEnabled = viewState.value.isBiometricEnabled
        if (isEnabled) {
            updateViewState { copy(isDisableBiometricDialogVisible = true) }
        } else {
            if (biometricInformationProvider.hasBiometricSetUp()) {
                if (passphraseMemoryCache.hasPassphrase()) {
                    authenticateUsingBiometryPrompt()
                } else {
                    emitSideEffect(NavigateToGetPassphrase)
                }
            } else {
                updateViewState { copy(isBiometricEnabled = false, isConfigureBiometricDialogVisible = true) }
            }
        }
    }

    fun authenticateUsingBiometryPrompt() {
        try {
            emitSideEffect(LaunchBiometricPrompt(biometricCipher.getBiometricEncryptCipher()))
        } catch (exception: KeyPermanentlyInvalidatedException) {
            invalidateBiometricKey(exception)
        } catch (exception: Exception) {
            biometryShowError(exception)
        }
    }

    fun disableBiometric() {
        val selectedAccount = getSelectedAccountUseCase.execute(Unit).selectedAccount
        removePassphraseUseCase.execute(UserIdInput(requireNotNull(selectedAccount)))
        systemPromptCipherHolder.discard()
        updateViewState { copy(isDisableBiometricDialogVisible = false, isBiometricEnabled = false) }
    }
}
