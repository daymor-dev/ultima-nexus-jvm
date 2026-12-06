plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Push notification backend: the PushNotificationSender that fulfils the " +
        "vendor-neutral NotificationPort for the push channel by posting a title-and-body message envelope to a " +
        "device-messaging provider's REST API through the framework's HttpClientPort, addressing one device " +
        "registration token per request."

dependencies {
    api(projects.applicationContractHttp)
    api(projects.applicationContractNotification)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
