plugins {
    id("passbolt.android.library")
}

dependencies {
    implementation(platform(libs.koin.bom))
    implementation(libs.koin)
    implementation(libs.retrofit)
    implementation(libs.okhttp)
    implementation(libs.gson)

    testImplementation(libs.mockwebserver)
}

android {
    namespace = "com.passbolt.mobile.android.services.assetlinks"
}
