plugins {
    alias(libs.plugins.composereader.jvm.library)
}

description = "FB2 book opener for ComposeReader."

dependencies {
    api(project(":composereader:core-model"))
    implementation(libs.kotlinx.coroutines.core)
    implementation(libs.kxml2)
    implementation(libs.okio)

    testImplementation(libs.junit)
}
