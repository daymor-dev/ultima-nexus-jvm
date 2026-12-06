plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM Read-Group Example - Cross-feature app composing @Queryable, @Patch, @Bulk, @Async."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "Queryable", "Patch", "Bulk", "Async", "Filter")
