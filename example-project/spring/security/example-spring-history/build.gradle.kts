plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Audit-History Example - Focused annotation-driven app showing @History queryable revision trails."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "Queryable", "PersistJpa", "Events", "History")

dependencies { functionalTestImplementation(libs.assertj.core) }
