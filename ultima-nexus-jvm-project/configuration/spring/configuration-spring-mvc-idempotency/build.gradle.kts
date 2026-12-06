plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the @Idempotent-aware IdempotencyKeyFilter and a default " +
        "Caffeine-backed IdempotencyStore (10 minute TTL, 10 000 entries) so retry-safe write endpoints honour " +
        "the draft-ietf-httpapi-idempotency-key-header-08 contract out of the box."

dependencies {
    "integrationTestImplementation"(projects.springWebBulk)
    "integrationTestImplementation"(projects.springWebMvcIdempotency)
    api(projects.springWebBulk)
    api(projects.springWebMvcIdempotency)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.h2)
    "integrationTestImplementation"(libs.jackson3.databind)
    "integrationTestImplementation"(libs.lettuce.core)
    "integrationTestImplementation"(libs.spring.data.redis)
    "integrationTestImplementation"(libs.spring.jdbc)
    "integrationTestImplementation"(libs.testcontainers)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.webmvc)
    implementation(libs.caffeine)
    compileOnly(libs.jackson3.databind)
    compileOnly(libs.spring.data.redis)
    compileOnly(libs.spring.jdbc)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
