plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Managed-webhook contracts: the WebhookSubscriptionPort an external consumer " +
        "registers a delivery endpoint through, the WebhookDispatchPort that signs and sends one attempt, the " +
        "WebhookDeliveryPort recording every attempt so a failure is queryable and replayable, and the " +
        "StandardWebhookSigner producing the Standard Webhooks signature a consumer verifies authenticity with."
