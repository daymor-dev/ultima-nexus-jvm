plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Notification Example - Focused annotation-driven app showing @SendNotification channel sends in isolation."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistJpa", "SendNotification", "Queryable")

dependencies {

    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
