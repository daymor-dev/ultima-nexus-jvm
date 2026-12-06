plugins {
    id("dev.daymor.ultimanexus.jvm.gradle.bundle.ultima-nexus-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.feature.kotlin-wasm-web")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.kotlin.compose)
    alias(libs.plugins.compose.multiplatform)
}

description =
    "Ultima Nexus JVM Multiplatform Example App - The multiplatform half of the offline frontend example: the " +
        "Compose screens, state holder, navigation graph and offline repository the backend's annotation processor " +
        "generates for this module's shared source set."

group = "dev.daymor.ultimanexus.jvm.example"

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                implementation("dev.daymor.ultimanexus.jvm:kmp-shell:${project.version}")
                implementation(libs.compose.runtime)
                implementation(libs.compose.foundation)
                @Suppress("DEPRECATION")
                implementation(libs.compose.material3)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
            }
        }
        iosMain {
            dependencies {
                implementation(libs.ktor.client.darwin)
            }
        }
        jvmMain {
            dependencies {
                implementation(compose.desktop.currentOs)
                implementation(libs.ktor.client.okhttp)
            }
        }
        wasmJsMain {
            dependencies {
                implementation(libs.ktor.client.js)
            }
        }
    }
}

compose.desktop {
    application {
        mainClass = "dev.daymor.ultimanexus.jvm.example.spring.frontend.multiplatform.DesktopAppKt"
    }
}
