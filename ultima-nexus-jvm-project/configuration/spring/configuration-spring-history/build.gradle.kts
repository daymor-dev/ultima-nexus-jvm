plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractHistory)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(projects.springHistory)
    api(libs.jackson3.databind)
    api(libs.jakarta.validation.api)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Audit history: merges every generated audited-entity contribution into " +
        "one registry, registers the bridge recording a revision per committed change, and wraps the read port so " +
        "a caller's field restrictions apply to a trail exactly as they do to the entity."
