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
    api(projects.springPrivacy)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.annotationJvm)
    testImplementation(projects.applicationException)
    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Configuration - Data-privacy wiring: publishes the SubjectErasureOrchestrator driving every " +
        "generated per-entity contribution in graph order, wrapped in the disclosing port that applies the caller's " +
        "field restrictions so the privacy endpoint cannot be used to read around them."
