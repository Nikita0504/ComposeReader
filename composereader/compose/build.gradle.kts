plugins {
    alias(libs.plugins.composereader.android.library.compose)
}

description = "Jetpack Compose reader UI and renderer for ComposeReader."

android {
    namespace = "com.dev.composereader.compose"

    defaultConfig {
        consumerProguardFiles("consumer-rules.pro")
    }
}

dependencies {
    api(project(":composereader:core-model"))
    api(platform(libs.androidx.compose.bom))

    api(libs.androidx.compose.runtime)
    api(libs.androidx.compose.ui)
    api(libs.androidx.compose.foundation)
    implementation(libs.androidx.compose.material3)
    implementation(libs.kotlinx.coroutines.core)

    testImplementation(libs.junit)
    androidTestImplementation(libs.androidx.compose.ui.test.junit4)
    androidTestImplementation(libs.androidx.junit)
    debugImplementation(libs.androidx.compose.ui.test.manifest)
}
