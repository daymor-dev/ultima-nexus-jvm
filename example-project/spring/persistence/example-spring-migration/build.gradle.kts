plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Migration Example - Focused annotation-driven app showing @GenerateMigration in isolation."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateTests", "GenerateMigration")

dependencies { runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}") }
