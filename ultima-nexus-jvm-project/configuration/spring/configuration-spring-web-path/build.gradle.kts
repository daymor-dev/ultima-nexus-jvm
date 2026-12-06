plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Configuration - The transport-neutral web-path properties (ultima-nexus.web.api-prefix, " +
        "default /api) that say where the REST API mounts. Carries no web-stack dependency, so the servlet and " +
        "reactive path auto-configurations, the security filter chain, and the hypermedia links all read one " +
        "source of truth without any of them forcing Spring MVC or WebFlux onto a consumer's classpath."

dependencies {
    api(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
