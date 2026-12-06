plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Observability Example - Focused annotation-driven app showing @Observed + @Logged in isolation."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "Observed", "Logged")
