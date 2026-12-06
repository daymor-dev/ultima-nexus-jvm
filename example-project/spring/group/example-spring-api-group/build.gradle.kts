plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM API-Group Example - App composing the @CrudApi and @ReadOnlyApi bundles."

extra["featuresCovered"] = listOf("CrudApi", "ReadOnlyApi", "GenerateDto", "GenerateTests")
