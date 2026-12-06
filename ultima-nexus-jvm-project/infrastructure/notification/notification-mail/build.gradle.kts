plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Mail notification backend: the MailNotificationSender that fulfils the " +
        "vendor-neutral NotificationPort for the mail channel over Spring's JavaMailSender, carrying the subject, " +
        "an alternative text and HTML body, and the neutral NotificationAttachment payloads as real MIME " +
        "attachments, the richest of the notification channels."

dependencies {
    api(projects.applicationContractNotification)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.greenmail)
    "integrationTestImplementation"(libs.greenmail.junit5)
    "integrationTestImplementation"(libs.jakarta.mail.api)
    "integrationTestImplementation"(libs.spring.context.support)
    "integrationTestRuntimeOnly"(libs.junit.jupiter.engine)
    api(libs.spring.context.support)
    implementation(libs.jakarta.mail.api)
    implementation(libs.spring.core)
    runtimeOnly(libs.spring.boot.starter.mail)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
