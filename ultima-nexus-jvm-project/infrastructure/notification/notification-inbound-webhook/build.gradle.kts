plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Inbound webhook notification receiver: the InboundWebhookReceiver that turns " +
        "a provider's delivery receipt into a single call on the vendor-neutral InboundNotificationPort, with " +
        "constant-time HMAC signature verification, at-least-once delivery collapsed to one effective handling " +
        "through an InboundMessageLedger, and the work run off the request thread so a provider is acknowledged " +
        "before it times out and redelivers."

dependencies {
    api(projects.applicationContractNotification)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
