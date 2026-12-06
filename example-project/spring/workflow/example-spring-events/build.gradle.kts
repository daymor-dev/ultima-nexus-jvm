plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM Events Example - Focused annotation-driven app showing @Events in isolation."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "Events")
