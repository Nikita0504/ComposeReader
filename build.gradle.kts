// Top-level build file where you can add configuration options common to all sub-projects/modules.
plugins {
    alias(libs.plugins.android.application) apply false
    alias(libs.plugins.android.library) apply false
    alias(libs.plugins.kotlin.compose) apply false

    alias(libs.plugins.composereader.android.application) apply false
    alias(libs.plugins.composereader.android.application.compose) apply false
    alias(libs.plugins.composereader.android.library) apply false
    alias(libs.plugins.composereader.android.library.compose) apply false
}