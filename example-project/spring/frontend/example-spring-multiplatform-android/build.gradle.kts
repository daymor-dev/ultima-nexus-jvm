plugins {
    id("dev.daymor.ultimanexus.jvm.gradle.feature.android-application")
    alias(libs.plugins.kotlin.compose)
}

description =
    "Ultima Nexus JVM Multiplatform Example (Android) - The installable shell around the generated " +
        "Compose screens, so the multiplatform example runs on a device or emulator rather than only " +
        "compiling for one."

group = "dev.daymor.ultimanexus.jvm.example"

dependencies {
    implementation(projects.exampleSpringMultiplatformApp)
    implementation(libs.androidx.activity.compose)
    implementation(libs.ktor.client.okhttp)
}
