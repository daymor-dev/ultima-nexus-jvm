plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Chat notification backend: the ChatNotificationSender that fulfils the " +
        "vendor-neutral NotificationPort for the chat channel by posting a text-and-blocks message to a team-chat " +
        "provider's incoming-webhook endpoint through the framework's HttpClientPort, treating each recipient as a " +
        "conversation the message is delivered to."

dependencies {
    api(projects.applicationContractHttp)
    api(projects.applicationContractNotification)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
