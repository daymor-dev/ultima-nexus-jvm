plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.applicationContractTenancy)
    api(projects.applicationContractWebhook)
    api(projects.springWebhook)
    api(libs.jackson3.databind)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.http.client)
    api(libs.spring.boot.restclient)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(projects.httpClientRequestFactory)
    implementation(libs.spring.web)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Configuration - Managed-webhook wiring: publishes the Standard Webhooks signer, the " +
        "dispatcher on a RestClient every application RestClientCustomizer reaches, the configured retry schedule, " +
        "the delivery pipeline, the bridge offering domain events to it and the poll that attempts what has come " +
        "due — each independent of where subscriptions are stored, so a relational or reactive backend contributes " +
        "only its own stores."
