plugins {
    alias(libs.plugins.composereader.jvm.library)
}

description = "Core models and contracts for ComposeReader."

dependencies {
    api(libs.okio)

    testImplementation(libs.junit)
}
