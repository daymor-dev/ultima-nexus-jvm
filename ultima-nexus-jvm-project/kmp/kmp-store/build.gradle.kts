plugins {
    id("dev.daymor.ultimanexus.jvm.gradle.feature.kotlin-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.feature.publish-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-kotlin")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-gradle")
    alias(libs.plugins.kotlin.serialization)
}

description =
    "Ultima Nexus JVM KMP - multiplatform offline-store runtime: the neutral EntityStore, pending-write queue and " +
        "sync engine a generated offline store is written against, with in-memory implementations so every target " +
        "has a working store before any database engine is wired in."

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
            }
        }
    }
}

spotless {
    kotlin {
        targetExclude(
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/store/generated/TicketOfflineRepository.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/store/generated/PlayEventOfflineRepository.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/store/generated/OfflineData.kt",
        )
    }
}
