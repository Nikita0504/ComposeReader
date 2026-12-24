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

    testImplementation(libs.junit)
}

