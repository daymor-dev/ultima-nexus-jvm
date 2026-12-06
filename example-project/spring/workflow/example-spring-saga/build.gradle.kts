plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Saga Example - Focused annotation-driven app showing a multi-step business transaction that " +
        "undoes itself by compensation, with a pivot step past which the saga is driven forward rather than unwound."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "PersistJpa", "Saga", "SagaStep")

dependencies { functionalTestImplementation(libs.assertj.core) }
