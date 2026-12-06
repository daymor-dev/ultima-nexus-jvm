plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the @DeprecatedApi-aware WebFilter that emits RFC 9745 " +
        "Deprecation, RFC 8594 Sunset and RFC 8288 Link successor-version response headers on the reactive stack, " +
        "where a HandlerInterceptor is never invoked. The ultima-nexus.openapi.deprecation.enabled switch is the " +
        "one the servlet auto-configuration reads, so both stacks are turned off the same way."

dependencies {
    api(projects.springWebfluxDeprecation)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.webflux)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.web)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
