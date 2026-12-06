plugins {
    id("dev.daymor.ultimanexus.jvm.gradle.feature.kotlin-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.feature.publish-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-kotlin")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-gradle")
    alias(libs.plugins.kotlin.serialization)
}

description =
    "Ultima Nexus JVM KMP - multiplatform account client runtime: the routes of the local account module, a session " +
        "that keeps its tokens renewed and tells the application when it ends, and an accessor for the claims of the " +
        "access token, so an application signs people in without hand-written HTTP or token code on any target."

group = "dev.daymor.ultimanexus.jvm"

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(libs.kotlinx.coroutines.core)
                api(libs.kotlinx.serialization.json)

                api(projects.kmpClient)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
            }
        }
    }
}
