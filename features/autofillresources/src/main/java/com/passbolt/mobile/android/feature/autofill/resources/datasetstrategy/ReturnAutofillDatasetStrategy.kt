package com.passbolt.mobile.android.feature.autofill.resources.datasetstrategy

interface ReturnAutofillDatasetStrategy {
    suspend fun returnDataset(payload: AutofillPayload)
}
