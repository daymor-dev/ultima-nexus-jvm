plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM State-Machine Example - Focused annotation-driven app showing @StateMachine + @Transition."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "StateMachine", "Transition")

dependencies {

    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
