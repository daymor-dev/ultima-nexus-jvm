plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Managed-Webhook Example - Focused annotation-driven app showing @WebhookSubscribable " +
        "subscription registration and signed, retried event delivery."

extra["featuresCovered"] =
    listOf("GenerateStack", "GenerateDto", "GenerateTests", "Queryable", "PersistJpa", "Events", "WebhookSubscribable")

dependencies { functionalTestImplementation(libs.assertj.core) }
