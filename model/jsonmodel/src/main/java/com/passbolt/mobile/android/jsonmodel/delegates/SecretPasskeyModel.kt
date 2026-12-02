package com.passbolt.mobile.android.jsonmodel.delegates

import com.google.gson.annotations.SerializedName

class SecretPasskeyModel(
    @SerializedName("rp_id")
    val rpId: String?,
    @SerializedName("credential_id")
    val credentialId: String?,
    @SerializedName("private_key")
    val privateKey: String?,
    @SerializedName("user_display_name")
    val userDisplayName: String?,
)
