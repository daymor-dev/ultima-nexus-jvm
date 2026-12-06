plugins {
    id("dev.daymor.ultimanexus.jvm.gradle.feature.kotlin-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.feature.publish-multiplatform")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-kotlin")
    id("dev.daymor.ultimanexus.jvm.gradle.check.format-gradle")
    alias(libs.plugins.kotlin.serialization)
    alias(libs.plugins.sqldelight)
}

description =
    "Ultima Nexus JVM KMP - SQLDelight backend for the multiplatform store: a durable EntityStore and pending-write " +
        "queue behind the framework's neutral store contract, so a generated offline repository survives a restart " +
        "without naming a database engine in its own source."

group = "dev.daymor.ultimanexus.jvm"

kotlin {
    sourceSets {
        commonMain {
            dependencies {
                api(projects.kmpStore)
                implementation(projects.kmpClient)
                api(libs.sqldelight.runtime)
                implementation(libs.sqldelight.async.extensions)
                implementation(libs.sqldelight.coroutines.extensions)
                implementation(libs.kotlinx.coroutines.core)
                implementation(libs.kotlinx.serialization.json)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
            }
        }
        androidMain { dependencies { implementation(libs.sqldelight.android.driver) } }
        appleMain { dependencies { implementation(libs.sqldelight.native.driver) } }
        jvmMain { dependencies { implementation(libs.sqldelight.sqlite.driver) } }
    }
}

sqldelight {
    databases {
        create("StoreDatabase") {
            packageName.set("dev.daymor.ultimanexus.kmp.store.sqldelight")

            generateAsync.set(true)
        }
    }
}
