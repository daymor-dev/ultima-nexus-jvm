plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Workflow-Group Example - Cross-feature app composing @StateMachine, @Transition, @Action, @Events."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "StateMachine", "Transition", "Action", "Events")

dependencies {

    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
