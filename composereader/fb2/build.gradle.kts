plugins {
    kotlin("jvm")
}

kotlin {
    explicitApi()
}

dependencies {
    api(project(":composereader:core-model"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kxml2)
    implementation(libs.okio)

    testImplementation(libs.junit)
}

