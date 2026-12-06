plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the notification channel backends from " +
        "ultima-nexus.notification.*: the mail backend fulfilling the vendor-neutral NotificationPort over the " +
        "application's configured mail transport, conditional on the absence of an application-supplied port so a " +
        "different channel backend can take over."

dependencies {
    api(projects.applicationContractNotification)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.context.support)
    implementation(projects.notificationMail)
    implementation(projects.notificationReactive)
    implementation(libs.slf4j.api)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.beans)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.reactor.core)
    testRuntimeOnly(libs.spring.web)
    testRuntimeOnly(libs.spring.webflux)
}
