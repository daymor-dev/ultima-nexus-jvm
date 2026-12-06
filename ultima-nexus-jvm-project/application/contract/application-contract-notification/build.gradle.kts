plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies { testImplementation(libs.assertj.core) }

description =
    "Ultima Nexus JVM Application - Channel-neutral notification contracts: the NotificationPort / " +
        "ReactiveNotificationPort send seams, the InboundNotificationPort / ReactiveInboundNotificationPort " +
        "receive seams, the NotificationTemplatePort rendering seam, and the vendor-neutral Notification / " +
        "NotificationResult / NotificationAttachment / InboundNotification carriers that decouple the generated " +
        "notification adapter from any concrete mail, SMS, push, chat, or webhook backend."
