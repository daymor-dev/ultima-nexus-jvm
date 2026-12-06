plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Opt-in notifications over the vendor-neutral NotificationPort. Pulls in the " +
        "notification auto-config and the mail backend, so configuring ultima-nexus.notification.mail.from is " +
        "enough to send; without it a logging port is registered instead, so a declared send runs and stays " +
        "visible rather than failing the context. Both stacks are covered: a reactive application also gets a " +
        "ReactiveNotificationPort, which moves the blocking SMTP send off the event loop. The provider-REST " +
        "channels (chat, SMS, push, webhook) stay opt-in behind their own modules, because each one needs its " +
        "own provider credentials rather than a shared default."

dependencies {
    api(projects.applicationContractNotification)
    api(projects.configurationSpringNotification)
    api(projects.notificationMail)
    api(projects.notificationReactive)
}
