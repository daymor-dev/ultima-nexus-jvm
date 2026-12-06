plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Spring Web - Transport-neutral ProblemDetail utilities for RFC 9457 responses: the " +
        "type-URI resolver, the field-level validation body both stacks render, and their bound properties."

dependencies {
    api(projects.applicationContractAi)
    api(projects.applicationException)
    api(projects.reactorFlow)
    api(projects.webException)
    api(libs.spring.boot)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.web)
    implementation(projects.annotationJvm)
    implementation(projects.applicationContractFile)
    implementation(projects.applicationContractHttp)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
