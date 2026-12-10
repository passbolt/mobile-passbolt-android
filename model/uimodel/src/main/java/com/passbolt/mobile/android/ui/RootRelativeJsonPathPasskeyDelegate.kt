package com.passbolt.mobile.android.ui

import com.google.gson.Gson
import com.google.gson.JsonElement
import com.google.gson.JsonParseException
import com.passbolt.mobile.android.jsonmodel.JSON_MODEL_GSON
import com.passbolt.mobile.android.jsonmodel.JsonModel
import com.passbolt.mobile.android.jsonmodel.jsonpathops.JsonPathsOps
import org.koin.core.component.KoinComponent
import org.koin.core.component.inject
import org.koin.core.qualifier.named
import kotlin.properties.ReadWriteProperty
import kotlin.reflect.KProperty

class RootRelativeJsonPathPasskeyDelegate(
    private val jsonPath: String,
) : ReadWriteProperty<JsonModel, MetadataPasskeyModel?>,
    KoinComponent {
    private val gson: Gson by inject(named(JSON_MODEL_GSON))
    private val jsonPathsOps: JsonPathsOps by inject()

    override fun getValue(
        thisRef: JsonModel,
        property: KProperty<*>,
    ): MetadataPasskeyModel? = jsonPathsOps.readOrNull(thisRef) { "$.$jsonPath" }?.let(::passkeyOrNull)

    override fun setValue(
        thisRef: JsonModel,
        property: KProperty<*>,
        value: MetadataPasskeyModel?,
    ) {
        if (value == null) {
            jsonPathsOps.delete(thisRef) { "$.$jsonPath" }
        } else {
            jsonPathsOps.setOrCreate(thisRef, { jsonPath }, gson.toJsonTree(value))
        }
    }

    private fun passkeyOrNull(passkey: JsonElement): MetadataPasskeyModel? =
        try {
            gson.fromJson(passkey, MetadataPasskeyModel::class.java)
        } catch (_: JsonParseException) {
            null
        }
}
