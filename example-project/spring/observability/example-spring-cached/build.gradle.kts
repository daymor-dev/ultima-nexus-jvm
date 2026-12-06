plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM Cached Example - Focused annotation-driven app showing @Cached in isolation."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "Cached")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:starter-spring-cache-caffeine:${project.version}")
    runtimeOnly(libs.spring.boot.starter.actuator)
}
