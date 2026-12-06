plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - SMS notification backend: the SmsNotificationSender that fulfils the " +
        "vendor-neutral NotificationPort for the SMS channel by posting a form-encoded message to a provider's REST " +
        "API through the framework's HttpClientPort, addressing each recipient individually as the providers " +
        "require."

dependencies {
    api(projects.applicationContractHttp)
    api(projects.applicationContractNotification)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
