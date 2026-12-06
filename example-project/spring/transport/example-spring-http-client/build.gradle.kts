plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description = "Ultima Nexus JVM HTTP-Client Example - Focused annotation-driven app showing @CallHttp outbound calls."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistJpa", "CallHttp")
