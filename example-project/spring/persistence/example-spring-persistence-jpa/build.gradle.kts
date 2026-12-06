plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Persistence-JPA Example - Explicit @ExposeRest + @PersistJpa puzzle-assembly of the " +
        "default stack, plus a @PersistOnly entity stored with no transport at all."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistJpa", "PersistOnly", "ExposeRest", "Unique")
