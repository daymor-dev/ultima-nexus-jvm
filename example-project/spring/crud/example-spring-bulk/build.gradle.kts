plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Bulk Example - Focused annotation-driven app showing @Bulk in isolation: batch saves, and " +
        "filtered writes that insist on a filter."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "Bulk", "Queryable")
