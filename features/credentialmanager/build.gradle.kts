plugins {
    id("passbolt.android.library")
    id(libs.plugins.compose.compiler.get().pluginId)
}

dependencies {
    implementation(project(":resources-domain"))
    implementation(project(":secrets-domain"))
    implementation(project(":serializers"))
    implementation(project(":uimodel"))
    implementation(project(":jsonmodel"))
    implementation(project(":webauthn"))
    implementation(project(":accounts-domain"))
    implementation(project(":architecture"))
    implementation(project(":navigation"))
    implementation(project(":localization"))
    implementation(project(":resourcetypes-domain"))
    implementation(project(":metadata-domain"))
    implementation(project(":metadatakeytrust"))
    implementation(project(":supportedresourcetypes"))
    implementation(project(":common"))
    implementation(project(":supportedresourcetypes"))
    implementation(project(":assetlinks"))
    implementation(project(":coreui"))
    implementation(project(":security"))
    implementation(project(":authentication"))
    implementation(project(":passphrasememorycache"))
    implementation(project(":auth-domain"))
    implementation(project(":encryptedstorage"))
    implementation(project(":envinfo"))
    implementation(project(":featureflags-domain"))
    implementation(project(":entity"))

    implementation(platform(libs.koin.bom))
    implementation(libs.koin)
    implementation(libs.koin.compose)
    implementation(libs.androidx.credentials)
    implementation(platform(libs.compose.bom))
    implementation(libs.compose.foundation)
    implementation(libs.compose.material3)
    implementation(libs.compose.lifecycle.viewmodel)
    implementation(libs.compose.activity)

    debugImplementation(libs.compose.ui.test.manifest)

    testImplementation(project(":commontest"))
    testImplementation(libs.gson)
    testImplementation(libs.json.path)
    testImplementation(libs.webauthn4j.core)

    androidTestImplementation(platform(libs.koin.bom))
    androidTestImplementation(libs.koin.test)
    androidTestImplementation(libs.koin.test.junit)
    androidTestImplementation(libs.android.tests.runner)
    androidTestImplementation(platform(libs.compose.bom))
    androidTestImplementation(libs.compose.ui.test.junit4)
}

android {
    namespace = "com.passbolt.mobile.android.feature.credentialmanager"
    buildFeatures {
        compose = true
    }
}
