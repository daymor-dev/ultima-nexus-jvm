plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Service-Discovery Example - Focused annotation-driven app showing a @CallHttp logical " +
        "service name resolved to a live instance and load-balanced across a configured fleet."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistJpa", "CallHttp")

dependencies { functionalTestImplementation(libs.assertj.core) }
