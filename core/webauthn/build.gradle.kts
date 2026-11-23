plugins {
    id("passbolt.android.library")
    id(libs.plugins.kotlin.serialization.get().pluginId)
}

dependencies {
    implementation(libs.kotlin.serializationcbor)
    implementation(libs.kotlin.serializationjson)
    implementation(platform(libs.koin.bom))
    implementation(libs.koin)

    testImplementation(libs.gson)
    testImplementation(libs.webauthn4j.core)
}

android {
    namespace = "com.passbolt.mobile.android.core.webauthn"
}
