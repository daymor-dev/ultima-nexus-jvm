plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive notification backend: the ReactiveNotificationSender that fulfils " +
        "the vendor-neutral ReactiveNotificationPort for every provider-REST channel by issuing the send through " +
        "the framework's ReactiveHttpClientPort, reusing each channel's own wire shape so a reactive write never " +
        "blocks on a provider API, plus the offloading sender that fulfils the same port over a channel whose only " +
        "client is blocking, such as SMTP."

dependencies {
    api(projects.applicationContractHttp)
    api(projects.applicationContractNotification)
    api(libs.reactor.core)
    implementation(projects.notificationChat)
    implementation(projects.notificationPush)
    implementation(projects.notificationSms)
    implementation(projects.notificationWebhook)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)

    allTestRuntimeOnly(libs.reactor.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
