plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Reactive HTTP-Client Example - Focused annotation-driven app showing @CallHttpReactive: " +
        "a WebFlux surface whose writes call a downstream service through the reactive HTTP client."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "ExposeReactiveRest", "CallHttpReactive")

dependencies {
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)

    functionalTestRuntimeOnly(libs.testcontainers.r2dbc)
}
