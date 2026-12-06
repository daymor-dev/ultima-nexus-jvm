plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description = "Ultima Nexus JVM Spring Crypto - AES-GCM JPA AttributeConverters for field-level encryption."

dependencies {
    api(libs.jakarta.persistence.api)
    api(libs.spring.beans)
    api(libs.spring.context)

    integrationTestImplementation(libs.spring.beans)
    integrationTestImplementation(libs.spring.test)
    integrationTestRuntimeOnly(libs.logback.classic)
    integrationTestRuntimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.boot)
}
