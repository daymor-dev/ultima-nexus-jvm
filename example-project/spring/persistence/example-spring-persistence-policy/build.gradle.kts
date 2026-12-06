plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Persistence-Policy Example - Focused annotation-driven app showing @PersistencePolicy retry."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateTests", "PersistencePolicy")

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-persistence:${project.version}")
    runtimeOnly("dev.daymor.ultimanexus.jvm:configuration-spring-persistence:${project.version}")
}
