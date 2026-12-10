package com.passbolt.mobile.android.feature.autofill.autofill

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.os.CancellationSignal
import android.service.autofill.AutofillService
import android.service.autofill.FillCallback
import android.service.autofill.FillRequest
import android.service.autofill.FillResponse
import android.service.autofill.SaveCallback
import android.service.autofill.SaveRequest
import com.passbolt.mobile.android.core.autofill.system.AssistStructureParser
import com.passbolt.mobile.android.core.autofill.system.classification.AutofillFieldClassifier
import com.passbolt.mobile.android.core.mvp.coroutinecontext.CoroutineLaunchContext
import com.passbolt.mobile.android.core.navigation.ActivityIntents
import com.passbolt.mobile.android.core.navigation.AutofillMode
import com.passbolt.mobile.android.core.navigation.AutofillType
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.launch
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import timber.log.Timber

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

@SuppressLint("UnspecifiedImmutableFlag")
class PassboltAutofillService :
    AutofillService(),
    KoinComponent {
    private val assistStructureParser: AssistStructureParser by inject()
    private val autofillFieldClassifier: AutofillFieldClassifier by inject()
    private val remoteViewsFactory: RemoteViewsFactory by inject()
    private val coroutineLaunchContext: CoroutineLaunchContext by inject()
    private val job = SupervisorJob()
    private val scope = CoroutineScope(job + coroutineLaunchContext.default)

    override fun onFillRequest(
        request: FillRequest,
        cancellationSignal: CancellationSignal,
        callback: FillCallback,
    ) {
        Timber.d("Received fill request ${request.id}")
        val fillJob =
            scope.launch {
                runCatching {
                    buildFillResponse(request)
                }.onFailure {
                    if (it is CancellationException) throw it
                    Timber.e(it, "Fill request ${request.id} failed")
                    callback.onFailure(it.message)
                }.onSuccess {
                    ensureActive()
                    callback.onSuccess(it)
                }
            }
        cancellationSignal.setOnCancelListener {
            Timber.d("Fill request ${request.id} cancelled")
            fillJob.cancel()
        }
    }

    override fun onSaveRequest(
        request: SaveRequest,
        callback: SaveCallback,
    ) {
        // save is currently not supported
    }

    override fun onDestroy() {
        job.cancel()
        super.onDestroy()
    }

    private suspend fun buildFillResponse(request: FillRequest): FillResponse? {
        val parsedAutofillStructures =
            assistStructureParser
                .parse(
                    request.fillContexts.last().structure,
                )

        val classification = autofillFieldClassifier.classifyFill(parsedAutofillStructures.structures)

        // autofillable views not found
        return if (parsedAutofillStructures.hasDifferentDomains || classification == null) {
            Timber.d("Fill request ${request.id}: no autofillable views or different web domains")
            null
        } else {
            Timber.d("Fill request ${request.id}: showing authentication prompt for ${classification.type}")
            FillResponse
                .Builder()
                .setAuthentication(
                    classification.allFields.map { it.id }.toTypedArray(),
                    autofillResourcesPendingIntent(
                        requestCode = request.id,
                        uri = classification.anchorDomain,
                        type = classification.type,
                    ).intentSender,
                    remoteViewsFactory.getAutofillSelectDropdown(),
                ).build()
        }
    }

    private fun autofillResourcesPendingIntent(
        requestCode: Int,
        uri: String?,
        type: AutofillType,
    ): PendingIntent =
        PendingIntent.getActivity(
            applicationContext,
            requestCode,
            ActivityIntents.autofill(
                context = this,
                autofillModeName = AutofillMode.AUTOFILL.name,
                uri = uri,
                autofillTypeName = type.name,
            ),
            PendingIntent.FLAG_CANCEL_CURRENT or PendingIntent.FLAG_MUTABLE,
        )
}
