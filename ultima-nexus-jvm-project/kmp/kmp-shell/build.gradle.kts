plugins {
    id("dev.daymor.ultimanexus.jvm.gradle.feature.kotlin-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.feature.publish-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-kotlin")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-gradle")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

description =
    "Ultima Nexus JVM KMP - multiplatform application shell runtime: the scaffold with its bars and tabs, the " +
        "session gate over the account client's state, the validation of a redirect URI and the session wiring the " +
        "generated composition root and platform entry points are written against."

group = "dev.daymor.ultimanexus.jvm"

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(libs.kotlinx.coroutines.core)
                api(libs.androidx.navigation.compose)
                api(libs.compose.runtime)
                api(libs.compose.foundation)
                @Suppress("DEPRECATION") api(libs.compose.material3)
                api(projects.kmpClient)
                api(projects.kmpFrontend)
                api(projects.kmpAccount)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
                implementation(libs.kotlinx.serialization.json)
                implementation(projects.kmpStore)
            }
        }
        jvmTest {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.compose.ui.test)
            }
        }
    }
}

spotless {
    kotlin {
        targetExclude("src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/shell/fixture/frontend/compose/NotesApp.kt")
    }
}
