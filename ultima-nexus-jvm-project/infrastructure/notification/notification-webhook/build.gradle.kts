plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Webhook notification backend: the WebhookNotificationSender that fulfils the " +
        "vendor-neutral NotificationPort for the webhook channel by posting the neutral Notification as JSON " +
        "through the framework's HttpClientPort, the lowest-common-denominator channel and the escape hatch for a " +
        "provider with no first-class backend."

dependencies {
    api(projects.applicationContractHttp)
    api(projects.applicationContractNotification)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
