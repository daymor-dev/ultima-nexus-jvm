plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM Async Example - Focused annotation-driven app showing @Async in isolation."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "Async")
