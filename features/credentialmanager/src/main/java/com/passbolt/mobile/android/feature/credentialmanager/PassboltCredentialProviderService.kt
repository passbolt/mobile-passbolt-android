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

package com.passbolt.mobile.android.feature.credentialmanager

import android.os.Build
import android.os.CancellationSignal
import android.os.OutcomeReceiver
import androidx.annotation.RequiresApi
import androidx.credentials.exceptions.ClearCredentialException
import androidx.credentials.exceptions.CreateCredentialException
import androidx.credentials.exceptions.GetCredentialException
import androidx.credentials.provider.BeginCreateCredentialRequest
import androidx.credentials.provider.BeginCreateCredentialResponse
import androidx.credentials.provider.BeginCreatePasswordCredentialRequest
import androidx.credentials.provider.BeginCreatePublicKeyCredentialRequest
import androidx.credentials.provider.BeginGetCredentialRequest
import androidx.credentials.provider.BeginGetCredentialResponse
import androidx.credentials.provider.BeginGetPasswordOption
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
import androidx.credentials.provider.CallingAppInfo
import androidx.credentials.provider.CreateEntry
import androidx.credentials.provider.CredentialEntry
import androidx.credentials.provider.CredentialProviderService
import androidx.credentials.provider.ProviderClearCredentialStateRequest
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import com.passbolt.mobile.android.core.webauthn.WebAuthnCaller
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.async
import kotlinx.coroutines.coroutineScope
import kotlinx.coroutines.launch
import kotlinx.coroutines.withTimeoutOrNull
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

@RequiresApi(Build.VERSION_CODES.UPSIDE_DOWN_CAKE)
class PassboltCredentialProviderService :
    CredentialProviderService(),
    KoinComponent {
    private val callerIdentityResolver: CallerIdentityResolver by inject()
    private val passkeyBeginPhaseResolver: PasskeyBeginPhaseResolver by inject()
    private val passwordBeginPhaseResolver: PasswordBeginPhaseResolver by inject()
    private val passkeyEntriesBuilder: PasskeyEntriesBuilder by inject()
    private val passwordEntriesBuilder: PasswordEntriesBuilder by inject()
    private val systemBiometricPromptDataProvider: SystemBiometricPromptDataProvider by inject()
    private val coroutineLaunchContext: CoroutineLaunchContext by inject()

    private val serviceJob = SupervisorJob()
    private val serviceScope by lazy { CoroutineScope(serviceJob + coroutineLaunchContext.io) }

    override fun onBeginGetCredentialRequest(
        request: BeginGetCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginGetCredentialResponse, GetCredentialException>,
    ) {
        val passkeyOptions = request.beginGetCredentialOptions.filterIsInstance<BeginGetPublicKeyCredentialOption>()
        val passwordOptions = request.beginGetCredentialOptions.filterIsInstance<BeginGetPasswordOption>()
        val callingAppInfo = request.callingAppInfo
        val hasSupportedOption = passkeyOptions.isNotEmpty() || passwordOptions.isNotEmpty()
        if (!hasSupportedOption || callingAppInfo == null) {
            Timber.d(
                "[CredMan] Begin get request answered empty, passkey option present: %b, password option present: %b, caller known: %b",
                passkeyOptions.isNotEmpty(),
                passwordOptions.isNotEmpty(),
                callingAppInfo != null,
            )
            callback.onResult(BeginGetCredentialResponse())
            return
        }
        Timber.d(
            "[CredMan] Begin get request from a known caller, passkey option present: %b, password option present: %b",
            passkeyOptions.isNotEmpty(),
            passwordOptions.isNotEmpty(),
        )
        answer(cancellationSignal, callback, emptyResponse = BeginGetCredentialResponse()) {
            credentialEntriesResponse(passkeyOptions, passwordOptions, callingAppInfo)
        }
    }

    private suspend fun credentialEntriesResponse(
        passkeyOptions: List<BeginGetPublicKeyCredentialOption>,
        passwordOptions: List<BeginGetPasswordOption>,
        callingAppInfo: CallingAppInfo,
    ): BeginGetCredentialResponse {
        val caller = callerIdentityResolver.resolve(callingAppInfo)?.caller
        if (caller == null) {
            Timber.d("[CredMan] Begin get request answered empty, the caller cannot be identified")
            return BeginGetCredentialResponse()
        }
        return coroutineScope {
            val passkeyLookup = async { passkeyEntries(passkeyOptions, caller) }
            val passwordLookup = async { passwordEntries(passwordOptions, caller) }
            buildCredentialEntriesResponse(
                passkeyEntries = passkeyLookup.await(),
                passkeyOptionsById = passkeyOptions.associateBy { it.id },
                passwordEntries = passwordLookup.await(),
                passwordOptionsById = passwordOptions.associateBy { it.id },
            )
        }
    }

    private suspend fun passkeyEntries(
        passkeyOptions: List<BeginGetPublicKeyCredentialOption>,
        caller: WebAuthnCaller,
    ): List<PasskeyEntry> =
        if (passkeyOptions.isEmpty()) {
            emptyList()
        } else {
            withinBudget(PASSKEY_ENTRY_TYPE) {
                passkeyBeginPhaseResolver.passkeyEntries(
                    options = passkeyOptions.map { PasskeyGetOption(it.id, it.requestJson) },
                    caller = caller,
                )
            }
        }

    private suspend fun passwordEntries(
        passwordOptions: List<BeginGetPasswordOption>,
        caller: WebAuthnCaller,
    ): List<PasswordEntry> =
        if (passwordOptions.isEmpty()) {
            emptyList()
        } else {
            withinBudget(PASSWORD_ENTRY_TYPE) {
                passwordBeginPhaseResolver.passwordEntries(
                    options = passwordOptions.map { PasswordGetOption(it.id, it.allowedUserIds) },
                    caller = caller,
                )
            }
        }

    private fun buildCredentialEntriesResponse(
        passkeyEntries: List<PasskeyEntry>,
        passkeyOptionsById: Map<String, BeginGetPublicKeyCredentialOption>,
        passwordEntries: List<PasswordEntry>,
        passwordOptionsById: Map<String, BeginGetPasswordOption>,
    ): BeginGetCredentialResponse {
        val credentialEntries = buildCredentialEntries(passkeyEntries, passkeyOptionsById, passwordEntries, passwordOptionsById)
        Timber.d(
            "[CredMan] Begin get request answered, passkey entries offered: %b, password entries offered: %b",
            passkeyEntries.isNotEmpty(),
            passwordEntries.isNotEmpty(),
        )
        return BeginGetCredentialResponse(credentialEntries = credentialEntries)
    }

    private fun buildCredentialEntries(
        passkeyEntries: List<PasskeyEntry>,
        passkeyOptionsById: Map<String, BeginGetPublicKeyCredentialOption>,
        passwordEntries: List<PasswordEntry>,
        passwordOptionsById: Map<String, BeginGetPasswordOption>,
    ): List<CredentialEntry> {
        if (passkeyEntries.isEmpty() && passwordEntries.isEmpty()) {
            return emptyList()
        }
        val biometricPromptData = systemBiometricPromptDataProvider.provide()
        val passkeyCredentialEntries: List<CredentialEntry> =
            passkeyEntries.map { entry ->
                passkeyEntriesBuilder.credentialEntry(entry, passkeyOptionsById.getValue(entry.optionId), biometricPromptData)
            }
        val passwordCredentialEntries: List<CredentialEntry> =
            passwordEntries.map { entry ->
                passwordEntriesBuilder.credentialEntry(entry, passwordOptionsById.getValue(entry.optionId), biometricPromptData)
            }
        return passkeyCredentialEntries + passwordCredentialEntries
    }

    override fun onBeginCreateCredentialRequest(
        request: BeginCreateCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginCreateCredentialResponse, CreateCredentialException>,
    ) {
        when (request) {
            is BeginCreatePublicKeyCredentialRequest -> {
                Timber.d("[CredMan] Begin create passkey request")
                answerWithinBudget(cancellationSignal, callback, emptyResponse = BeginCreateCredentialResponse()) {
                    createEntryResponse(passkeyCreateEntry(request))
                }
            }
            is BeginCreatePasswordCredentialRequest -> {
                Timber.d("[CredMan] Begin create password request")
                answerWithinBudget(cancellationSignal, callback, emptyResponse = BeginCreateCredentialResponse()) {
                    createEntryResponse(passwordCreateEntry(request))
                }
            }
            else -> {
                Timber.d("[CredMan] Begin create request answered empty, neither a passkey nor a password request")
                callback.onResult(BeginCreateCredentialResponse())
            }
        }
    }

    private suspend fun passkeyCreateEntry(request: BeginCreatePublicKeyCredentialRequest): CreateEntry? {
        val caller = request.callingAppInfo?.let(callerIdentityResolver::resolve)?.caller
        return passkeyBeginPhaseResolver.createEntryAccountEmail(request.requestJson, caller)?.let { accountEmail ->
            passkeyEntriesBuilder.createEntry(accountEmail, systemBiometricPromptDataProvider.provide())
        }
    }

    private suspend fun passwordCreateEntry(request: BeginCreatePasswordCredentialRequest): CreateEntry? {
        val caller = request.callingAppInfo?.let(callerIdentityResolver::resolve)?.caller
        return passwordBeginPhaseResolver.createEntryAccountEmail(caller)?.let { accountEmail ->
            passwordEntriesBuilder.createEntry(accountEmail, systemBiometricPromptDataProvider.provide())
        }
    }

    private fun createEntryResponse(createEntry: CreateEntry?): BeginCreateCredentialResponse {
        Timber.d("[CredMan] Begin create request answered, create entry offered: %b", createEntry != null)
        return BeginCreateCredentialResponse(createEntries = listOfNotNull(createEntry))
    }

    override fun onClearCredentialStateRequest(
        request: ProviderClearCredentialStateRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<Void?, ClearCredentialException>,
    ) {
        callback.onResult(null)
    }

    override fun onDestroy() {
        serviceJob.cancel()
        super.onDestroy()
    }

    private fun <RESPONSE : Any, ERROR : Exception> answerWithinBudget(
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<RESPONSE, ERROR>,
        emptyResponse: RESPONSE,
        respond: suspend () -> RESPONSE,
    ) {
        answer(cancellationSignal, callback, emptyResponse) {
            withTimeoutOrNull(BEGIN_PHASE_BUDGET_MILLIS) { respond() }
                ?: emptyResponse.also { Timber.w("[CredMan] Begin phase exceeded its budget, answering empty") }
        }
    }

    private fun <RESPONSE : Any, ERROR : Exception> answer(
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<RESPONSE, ERROR>,
        emptyResponse: RESPONSE,
        respond: suspend () -> RESPONSE,
    ) {
        val job =
            serviceScope.launch {
                val response =
                    try {
                        respond()
                    } catch (exception: CancellationException) {
                        throw exception
                    } catch (exception: Exception) {
                        Timber.e(exception, "[CredMan] Begin phase failed, answering empty")
                        emptyResponse
                    }
                callback.onResult(response)
            }
        cancellationSignal.setOnCancelListener { job.cancel() }
    }

    private suspend fun <ENTRY> withinBudget(
        entryType: String,
        lookUp: suspend () -> List<ENTRY>,
    ): List<ENTRY> =
        try {
            withTimeoutOrNull(BEGIN_PHASE_BUDGET_MILLIS) { lookUp() }
                ?: emptyList<ENTRY>().also {
                    Timber.w("[CredMan] The %s lookup exceeded its budget, its entries are left out", entryType)
                }
        } catch (exception: CancellationException) {
            throw exception
        } catch (exception: Exception) {
            Timber.e(exception, "[CredMan] The %s lookup failed, its entries are left out", entryType)
            emptyList()
        }

    private companion object {
        private const val BEGIN_PHASE_BUDGET_MILLIS = 2_000L
        private const val PASSKEY_ENTRY_TYPE = "passkey"
        private const val PASSWORD_ENTRY_TYPE = "password"
    }
}
