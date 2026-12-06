plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractSaga)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)

    allTestRuntimeOnly(libs.reactor.core)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive saga coordinator: runs a saga's steps and compensations inside the " +
        "reactive chain rather than blocking an event loop, applying the same ordering, pivot, and durable-log " +
        "guarantees as the blocking coordinator."
