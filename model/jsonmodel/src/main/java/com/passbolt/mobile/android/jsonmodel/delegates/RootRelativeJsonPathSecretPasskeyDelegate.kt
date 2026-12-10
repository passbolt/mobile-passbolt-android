package com.passbolt.mobile.android.jsonmodel.delegates

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.passbolt.mobile.android.jsonmodel.JSON_MODEL_GSON
import com.passbolt.mobile.android.jsonmodel.JsonModel
import com.passbolt.mobile.android.jsonmodel.jsonpathops.JsonPathsOps
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.qualifier.named
import kotlin.properties.ReadOnlyProperty
import kotlin.reflect.KProperty

class RootRelativeJsonPathSecretPasskeyDelegate(
    private val jsonPath: String,
) : ReadOnlyProperty<JsonModel, SecretPasskeyModel?>,
    KoinComponent {
    private val gson: Gson by inject(named(JSON_MODEL_GSON))
    private val jsonPathsOps: JsonPathsOps by inject()

    override fun getValue(
        thisRef: JsonModel,
        property: KProperty<*>,
    ): SecretPasskeyModel? = jsonPathsOps.readOrNull(thisRef) { "$.$jsonPath" }?.let(::passkeyOrNull)

    private fun passkeyOrNull(passkey: JsonElement): SecretPasskeyModel? =
        try {
            gson.fromJson(passkey, SecretPasskeyModel::class.java)
        } catch (_: JsonParseException) {
            null
        }
}
