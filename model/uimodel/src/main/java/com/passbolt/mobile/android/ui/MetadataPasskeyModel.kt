package com.passbolt.mobile.android.ui

import com.google.gson.annotations.SerializedName

data class MetadataPasskeyModel(
    @SerializedName("rp_id")
    val rpId: String?,
    @SerializedName("credential_id")
    val credentialId: String?,
    @SerializedName("user_handle")
    val userHandle: String?,
    @SerializedName("prf_support")
    val prfSupport: Boolean?,
)
