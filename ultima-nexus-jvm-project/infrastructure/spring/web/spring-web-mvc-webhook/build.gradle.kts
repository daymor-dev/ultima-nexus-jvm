plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractWebhook)
    api(libs.spring.web)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Managed-webhook web transport: the MvcControllerWebhookSubscription base " +
        "giving external consumers a self-service registry under /webhooks/subscriptions — register an endpoint " +
        "and receive its signing secret once, inspect how deliveries went, replay a failed one, rotate a lost " +
        "secret, revoke a subscription — with every operation scoped to the calling tenant."
