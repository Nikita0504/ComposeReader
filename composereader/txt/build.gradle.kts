plugins {
    alias(libs.plugins.composereader.jvm.library)
}

description = "TXT book opener for ComposeReader."

dependencies {
    api(project(":composereader:core-model"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.okio)

    testImplementation(libs.junit)
}
