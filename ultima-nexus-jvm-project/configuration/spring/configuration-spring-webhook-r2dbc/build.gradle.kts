plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractWebhook)
    api(projects.configurationSpringWebhook)
    api(projects.r2dbcWebhook)
    api(projects.springWebhook)
    api(libs.r2dbc.spi)
    api(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.http.client)
    api(libs.spring.boot.webclient)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.r2dbc)
    implementation(projects.httpClientWebclient)
    implementation(projects.r2dbcStartup)
    implementation(projects.reactorFlow)
    implementation(libs.spring.web)
    implementation(libs.spring.webflux)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jackson3.databind)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.spring.boot.r2dbc)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.r2dbc.h2)
}

description =
    "Ultima Nexus JVM Configuration - Non-blocking managed-webhook wiring: publishes the reactive subscription " +
        "registry, delivery record and their tables over the application's reactive connection factory (no Spring " +
        "Data R2DBC DatabaseClient bean needed), then the " +
        "dispatcher, the pipeline, the bridge offering each committed domain event to it and the poll draining what " +
        "has come due, so one event fans out to many endpoints without holding a thread per subscriber."
