plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the persistence-behavior runtime: the bean post-processor " +
        "that wraps each generated output-port bean with the retry, read-replica-routing, and port-metrics " +
        "behaviors its @PersistencePolicy selected, resolving the named policy's values from ultima-nexus.persistence.*. " +
        "A read replica routes side-effect-free reads to a secondary datasource; every behavior is gated on " +
        "ultima-nexus.persistence.enabled (default true)."

dependencies {
    api(projects.applicationContractMetrics)
    api(projects.applicationContractPersistence)
    api(projects.springPersistence)
    api(projects.springPersistenceRouting)
    api(libs.spring.aop)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(libs.slf4j.api)
    implementation(libs.spring.core)
    implementation(libs.spring.tx)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
