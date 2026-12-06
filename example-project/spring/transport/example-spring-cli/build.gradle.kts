plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM CLI Example - Focused annotation-driven app showing @ExposeCli command-line access."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "ExposeCli", "BusinessKey")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:cli:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:configuration-spring-cli:${project.version}")
}
