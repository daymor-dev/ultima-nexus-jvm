plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.applicationContractMetrics)
    api(projects.applicationContractResilience)
    api(projects.springResilience)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(libs.slf4j.api)
    implementation(libs.spring.aop)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.reactor.core)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Inbound resilience: binds the ultima-nexus.resilience.* policy values, " +
        "resolves each entity's named policy, and registers the bean post-processor that guards every generated " +
        "service so one concurrency bound and call budget protect every input transport at once."
