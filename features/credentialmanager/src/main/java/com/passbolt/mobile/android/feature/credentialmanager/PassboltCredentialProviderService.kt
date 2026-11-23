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
import androidx.credentials.provider.BeginCreatePublicKeyCredentialRequest
import androidx.credentials.provider.BeginGetCredentialRequest
import androidx.credentials.provider.BeginGetCredentialResponse
import androidx.credentials.provider.BeginGetPublicKeyCredentialOption
import androidx.credentials.provider.CallingAppInfo
import androidx.credentials.provider.CredentialProviderService
import androidx.credentials.provider.ProviderClearCredentialStateRequest
import androidx.credentials.provider.PublicKeyCredentialEntry
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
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
    private val passkeyEntriesBuilder: PasskeyEntriesBuilder by inject()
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
        val callingAppInfo = request.callingAppInfo
        if (passkeyOptions.isEmpty() || callingAppInfo == null) {
            Timber.d(
                "[CredMan] Begin get request answered empty, passkey option present: %b, caller known: %b",
                passkeyOptions.isNotEmpty(),
                callingAppInfo != null,
            )
            callback.onResult(BeginGetCredentialResponse())
            return
        }
        Timber.d("[CredMan] Begin get request for passkeys from a known caller")
        answerWithinBudget(cancellationSignal, callback, emptyResponse = BeginGetCredentialResponse()) {
            passkeyEntriesResponse(passkeyOptions, callingAppInfo)
        }
    }

    private suspend fun passkeyEntriesResponse(
        passkeyOptions: List<BeginGetPublicKeyCredentialOption>,
        callingAppInfo: CallingAppInfo,
    ): BeginGetCredentialResponse {
        val caller = callerIdentityResolver.resolve(callingAppInfo)?.caller
        if (caller == null) {
            Timber.d("[CredMan] Begin get request answered empty, the caller cannot be identified")
            return BeginGetCredentialResponse()
        }
        val entries =
            passkeyBeginPhaseResolver.passkeyEntries(
                options = passkeyOptions.map { PasskeyGetOption(it.id, it.requestJson) },
                caller = caller,
            )
        val credentialEntries = buildCredentialEntries(entries, optionsById = passkeyOptions.associateBy { it.id })
        Timber.d("[CredMan] Begin get request answered, passkey entries offered: %b", credentialEntries.isNotEmpty())
        return BeginGetCredentialResponse(credentialEntries = credentialEntries)
    }

    private fun buildCredentialEntries(
        entries: List<PasskeyEntry>,
        optionsById: Map<String, BeginGetPublicKeyCredentialOption>,
    ): List<PublicKeyCredentialEntry> {
        if (entries.isEmpty()) {
            return emptyList()
        }
        val biometricPromptData = systemBiometricPromptDataProvider.provide()
        return entries.map { entry ->
            passkeyEntriesBuilder.credentialEntry(entry, optionsById.getValue(entry.optionId), biometricPromptData)
        }
    }

    override fun onBeginCreateCredentialRequest(
        request: BeginCreateCredentialRequest,
        cancellationSignal: CancellationSignal,
        callback: OutcomeReceiver<BeginCreateCredentialResponse, CreateCredentialException>,
    ) {
        if (request !is BeginCreatePublicKeyCredentialRequest) {
            Timber.d("[CredMan] Begin create request answered empty, not a passkey request")
            callback.onResult(BeginCreateCredentialResponse())
            return
        }
        Timber.d("[CredMan] Begin create passkey request")
        answerWithinBudget(cancellationSignal, callback, emptyResponse = BeginCreateCredentialResponse()) {
            val createEntry =
                passkeyBeginPhaseResolver.createEntryAccountEmail()?.let { accountEmail ->
                    passkeyEntriesBuilder.createEntry(accountEmail, systemBiometricPromptDataProvider.provide())
                }
            Timber.d("[CredMan] Begin create request answered, create entry offered: %b", createEntry != null)
            BeginCreateCredentialResponse(createEntries = listOfNotNull(createEntry))
        }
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
        answer: suspend () -> RESPONSE,
    ) {
        val job =
            serviceScope.launch {
                val response =
                    try {
                        withTimeoutOrNull(BEGIN_PHASE_BUDGET_MILLIS) { answer() }
                            ?: emptyResponse.also { Timber.w("[CredMan] Begin phase exceeded its budget, answering empty") }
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

    private companion object {
        private const val BEGIN_PHASE_BUDGET_MILLIS = 2_000L
    }
}
