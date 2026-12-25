plugins {
    kotlin("jvm")
}

kotlin {
    explicitApi()
}

dependencies {
    api(project(":composereader:core-model"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.okio)

    testImplementation(libs.junit)
}
