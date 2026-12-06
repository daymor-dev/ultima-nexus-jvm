plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractPrivacy)
    api(projects.applicationContractSecurity)
    api(projects.r2dbcPrivacy)
    api(libs.r2dbc.spi)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.r2dbc)
    api(libs.spring.tx)
    implementation(projects.springPrivacy)
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.annotationJvm)
    testImplementation(projects.applicationException)
    testImplementation(projects.reactorFlow)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Configuration - Reactive data-privacy wiring: publishes the reactive per-subject key store a " +
        "crypto-shred destroys keys through and the reactive trail eraser, each conditional on the application " +
        "actually defining a connection factory."
