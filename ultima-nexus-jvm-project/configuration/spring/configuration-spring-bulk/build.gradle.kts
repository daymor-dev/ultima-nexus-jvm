plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Bulk and filtered-write runtime wiring: properties, transaction executor, predicate-driven write executor, idempotency hook, and HTTP idempotency-key replay interceptor."

dependencies {
    api(projects.applicationContractMetrics)
    api(projects.configurationSpringBulkCore)
    api(projects.springServiceBulk)
    api(projects.springWebBulk)
    api(projects.springWebMvcBulk)
    api(projects.springWebMvcIdempotency)
    api(libs.jakarta.servlet.api)
    api(libs.jakarta.validation.api)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.tx)
    api(libs.spring.web)
    api(libs.spring.webmvc)
    implementation(libs.slf4j.api)
    compileOnly(libs.jakarta.persistence.api)
    compileOnly(libs.spring.orm)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.persistence.api)
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.spring.orm)
}
