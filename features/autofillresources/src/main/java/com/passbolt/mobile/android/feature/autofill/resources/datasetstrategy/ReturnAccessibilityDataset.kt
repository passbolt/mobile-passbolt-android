package com.passbolt.mobile.android.feature.autofill.resources.datasetstrategy

import com.passbolt.mobile.android.core.autofill.accessibility.AccessibilityCommunicator

class ReturnAccessibilityDataset(
    private val autofillCallback: AutofillCallback,
    private val accessibilityCommunicator: AccessibilityCommunicator,
) : ReturnAutofillDatasetStrategy {
    override suspend fun returnDataset(payload: AutofillPayload) {
        accessibilityCommunicator.set(
            username = payload.username?.toByteArray(),
            password = payload.password?.toByteArray(),
            totpCode = payload.totpCode?.toByteArray(),
            uri = payload.uri,
        )
        autofillCallback.finishAutofill()
    }
}
