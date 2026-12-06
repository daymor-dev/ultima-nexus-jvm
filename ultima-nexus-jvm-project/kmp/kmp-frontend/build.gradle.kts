import org.jetbrains.kotlin.gradle.ExperimentalKotlinGradlePluginApi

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
    "Ultima Nexus JVM KMP - multiplatform frontend runtime: the neutral presentation-state, validation and " +
        "navigation types the generated Compose screens and their state holders are written against, so a generated " +
        "screen runs unchanged on every target the shared source set compiles to, browser included."

group = "dev.daymor.ultimanexus.jvm"

kotlin {
    @OptIn(ExperimentalKotlinGradlePluginApi::class)
    applyDefaultHierarchyTemplate {
        common {
            group("skiko") {
                withJvm()
                withIos()
                withWasmJs()
            }
        }
    }
    sourceSets {
        commonMain {
            dependencies {
                api(libs.kotlinx.coroutines.core)
                api(libs.kotlinx.serialization.json)
                api(libs.kotlinx.io.core)
                api(libs.androidx.navigation.compose)
                api(libs.compose.runtime)
                api(libs.compose.foundation)
                @Suppress("DEPRECATION") api(libs.compose.material3)

                api(projects.kmpClient)

                api(projects.kmpAccount)

                implementation(libs.okio)

                implementation(libs.crayfish)
            }
        }
        commonTest {
            dependencies {
                implementation(kotlin("test"))
                implementation(libs.kotlinx.coroutines.test)
                implementation(libs.ktor.client.mock)
            }
        }
        androidMain {
            dependencies {
                api(libs.androidx.activity.core)
                implementation(libs.androidx.browser)
            }
        }
        jvmMain { dependencies { implementation(libs.kotlinx.coroutines.core) } }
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
        targetExclude(
            "src/commonMain/kotlin/dev/daymor/ultimanexus/kmp/frontend/FrameworkTranslations.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/frontend/generated/TicketScreenState.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/frontend/generated/TicketScreens.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/frontend/generated/DefaultTicketScreens.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/frontend/generated/AppTheme.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/frontend/shelf/ShelfScreenState.kt",
            "src/commonTest/kotlin/dev/daymor/ultimanexus/kmp/frontend/shelf/DefaultShelfScreens.kt",
        )
    }
}
