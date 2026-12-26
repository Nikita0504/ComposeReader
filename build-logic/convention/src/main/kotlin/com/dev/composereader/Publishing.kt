package com.dev.composereader

import com.android.build.api.dsl.LibraryExtension
import java.net.URI
import org.gradle.api.Project
import org.gradle.api.plugins.JavaPluginExtension
import org.gradle.api.publish.PublishingExtension
import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.create
import org.gradle.kotlin.dsl.getByType
import org.gradle.kotlin.dsl.maven
import org.gradle.plugins.signing.SigningExtension

private const val PROJECT_URL = "https://github.com/Nikita0504/ComposeReader"

internal fun Project.configureJvmMavenPublishing() {
    pluginManager.apply("maven-publish")
    prepareSigning()
    afterEvaluate {
        val softwareComponents = components
        val moduleName: String = name
        val moduleDescription: String = description ?: "ComposeReader module $moduleName"

        extensions.configure<JavaPluginExtension> {
            withSourcesJar()
        }
        extensions.configure<PublishingExtension> {
            publications {
                create<MavenPublication>("maven") {
                    from(softwareComponents.getByName("java"))
                    configureComposeReaderPom(moduleName, moduleDescription)
                }
            }
        }
        configureRemoteRepository()
        configureSigning()
    }
}

internal fun Project.configureAndroidMavenPublishing() {
    pluginManager.apply("maven-publish")
    prepareSigning()
    extensions.configure<LibraryExtension> {
        publishing {
            singleVariant("release") {
                withSourcesJar()
            }
        }
    }
    afterEvaluate {
        val softwareComponents = components
        val moduleName: String = name
        val moduleDescription: String = description ?: "ComposeReader module $moduleName"

        extensions.configure<PublishingExtension> {
            publications {
                create<MavenPublication>("release") {
                    from(softwareComponents.getByName("release"))
                    configureComposeReaderPom(moduleName, moduleDescription)
                }
            }
        }
        configureRemoteRepository()
        configureSigning()
    }
}

private fun MavenPublication.configureComposeReaderPom(
    moduleName: String,
    moduleDescription: String,
) {
    pom {
        name.set("ComposeReader $moduleName")
        description.set(moduleDescription)
        url.set(PROJECT_URL)
        licenses {
            license {
                name.set("The Apache License, Version 2.0")
                url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
            }
        }
        developers {
            developer {
                id.set("Nikita0504")
                name.set("Nikita0504")
                email.set("zevnovnikita5@gmail.com")
            }
        }
        scm {
            connection.set("scm:git:https://github.com/Nikita0504/ComposeReader.git")
            developerConnection.set("scm:git:ssh://git@github.com/Nikita0504/ComposeReader.git")
            url.set(PROJECT_URL)
        }
    }
}

private fun Project.configureRemoteRepository() {
    val repositoryUrl: String? = providers.gradleProperty("publishRepositoryUrl").orNull
        ?: providers.environmentVariable("PUBLISH_REPOSITORY_URL").orNull
    if (repositoryUrl.isNullOrBlank()) return

    val repositoryName: String = providers.gradleProperty("publishRepositoryName").orNull ?: "remote"
    val username: String? = providers.gradleProperty("publishUsername").orNull
        ?: providers.environmentVariable("PUBLISH_USERNAME").orNull
    val password: String? = providers.gradleProperty("publishPassword").orNull
        ?: providers.environmentVariable("PUBLISH_PASSWORD").orNull
    val targetUri: URI = uri(repositoryUrl)

    extensions.configure<PublishingExtension> {
        repositories.maven {
            name = repositoryName
            url = targetUri
            if (!username.isNullOrBlank() && !password.isNullOrBlank()) {
                credentials {
                    this.username = username
                    this.password = password
                }
            }
        }
    }
}

private fun Project.prepareSigning() {
    if (signingKey().isNullOrBlank()) return
    pluginManager.apply("signing")
}

private fun Project.configureSigning() {
    val signingKey: String = signingKey()?.takeIf { it.isNotBlank() } ?: return
    val signingPassword: String? = providers.gradleProperty("signingPassword").orNull
        ?: providers.environmentVariable("SIGNING_PASSWORD").orNull
    val publishingExtension: PublishingExtension = extensions.getByType()

    extensions.configure<SigningExtension> {
        useInMemoryPgpKeys(signingKey, signingPassword)
        publishingExtension.publications.forEach { publication ->
            sign(publication)
        }
    }
}

private fun Project.signingKey(): String? {
    return providers.gradleProperty("signingKey").orNull
        ?: providers.environmentVariable("SIGNING_KEY").orNull
}
