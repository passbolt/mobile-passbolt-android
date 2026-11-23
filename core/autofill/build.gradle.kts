plugins {
    id("passbolt.android.library")
}

dependencies {
    implementation(project(":architecture"))
    implementation(project(":common"))
    implementation(project(":coreui"))
    implementation(project(":localization"))
    implementation(project(":navigation"))
    implementation(project(":uimodel"))
    implementation(project(":jsonmodel"))

    implementation(platform(libs.koin.bom))
    implementation(libs.koin)
    implementation(libs.okhttp)

    testImplementation(libs.junit)
    testImplementation(libs.truth)
    testImplementation(libs.mockito.kotlin)
}

android {
    namespace = "com.passbolt.mobile.android.core.autofill"

    buildFeatures {
        buildConfig = true
    }
}
