import com.android.build.api.dsl.LibraryExtension
import com.dev.composereader.configureAndroidMavenPublishing
import com.dev.composereader.configureKotlinAndroid
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.jetbrains.kotlin.gradle.dsl.KotlinAndroidProjectExtension

class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) {
        with(target) {
            pluginManager.apply("com.android.library")

            extensions.configure<LibraryExtension> {
                configureKotlinAndroid(this)
                defaultConfig.testInstrumentationRunner = "androidx.test.runner.AndroidJUnitRunner"
                testOptions.animationsDisabled = true
            }

            extensions.configure<KotlinAndroidProjectExtension> {
                explicitApi()
            }

            configureAndroidMavenPublishing()
        }
    }
}
