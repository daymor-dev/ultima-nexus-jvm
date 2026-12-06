plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractWebhook)
    api(projects.springWebhook)
    api(projects.springWebhookJpa)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.jdbc)
    api(libs.spring.context)
    api(libs.spring.jdbc)
    runtimeOnly(projects.configurationSpringWebhook)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.beans)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Configuration - Relational managed-webhook wiring: provisions the subscription and delivery " +
        "tables at startup and publishes the stores that hold the endpoints consumers registered and what each " +
        "event is owed to them — conditional on the application actually defining a data source."
