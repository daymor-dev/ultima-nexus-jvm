plugins {
    id("dev.daymor.ultimanexus.jvm.gradle.feature.kotlin-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.feature.publish-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-kotlin")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-gradle")
    alias(libs.plugins.kotlin.serialization)
}

description =
    "Ultima Nexus JVM KMP - multiplatform typed-client runtime: the KmpClientTransport contract the generated " +
        "multiplatform clients send through, with a Ktor-backed implementation and kotlinx-serialization codec, so a " +
        "generated client runs unchanged on every target the shared source set compiles to."

group = "dev.daymor.ultimanexus.jvm"

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(libs.ktor.client.core)
                api(libs.ktor.client.auth)
                api(libs.ktor.client.logging)
                api(libs.kotlinx.coroutines.core)
                api(libs.kotlinx.serialization.json)
                api(libs.kotlinx.io.core)
            }
        }
        jvmMain { kotlin.srcDir("src/jvmAndAndroidMain/kotlin") }
        androidMain { kotlin.srcDir("src/jvmAndAndroidMain/kotlin") }
        androidMain {
            dependencies {
                implementation(libs.androidx.biometric)
                implementation(libs.androidx.fragment)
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

spotless {
    kotlin {
        targetExclude(
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/client/generated/ShelfClient.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/client/generated/PlayClient.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/client/generated/PlayAggregation.kt",
        )
    }
}
