plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the service-discovery runtime that resolves a logical " +
        "@CallHttp service name to a live instance: the configured static resolver by default, replaced by the " +
        "Spring Cloud DiscoveryClient backend when a registry is on the classpath, with a round-robin instance " +
        "selector and matching reactive peer."

dependencies {
    api(projects.applicationContractDiscovery)
    api(projects.configurationSpringHttp)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    compileOnly(projects.discoverySpringCloud)
    compileOnly(libs.spring.cloud.commons)

    testImplementation(projects.discoverySpringCloud)
    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.cloud.commons)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.reactor.core)
}
