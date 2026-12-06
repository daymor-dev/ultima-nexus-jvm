plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Action Example - Focused annotation-driven app showing @Action methods beside a state machine."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "Action", "StateMachine", "Transition")

dependencies {

    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
