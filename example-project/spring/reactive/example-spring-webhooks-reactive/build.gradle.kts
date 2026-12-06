plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Reactive Managed-Webhook Example - Focused annotation-driven WebFlux + R2DBC app showing " +
        "@WebhookSubscribable on the reactive stack, with no explicit persistence annotation (the archetype " +
        "default decides): subscription registration and signed, retried event delivery without holding a " +
        "thread per subscriber."

extra["featuresCovered"] = listOf("GenerateStack", "GenerateDto", "GenerateTests", "Events", "WebhookSubscribable")

dependencies {
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestRuntimeOnly(libs.testcontainers.postgresql)
    functionalTestRuntimeOnly(libs.testcontainers.r2dbc)
}
