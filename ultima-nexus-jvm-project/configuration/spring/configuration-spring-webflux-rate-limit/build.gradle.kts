plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the @RateLimited-aware WebFilter that enforces rate limits " +
        "on the reactive stack, where a HandlerInterceptor is never invoked, plus the reactive USER / API_KEY / " +
        "IP / TENANT key resolver. The policy, window and BucketProvider backend selected by " +
        "ultima-nexus.rate-limit.backend come from the stack-neutral rate-limit auto-configuration the Spring MVC " +
        "module shares, so both stacks enforce the same limits and refuse a caller identically, and no servlet " +
        "type reaches a reactive classpath."

dependencies {
    api(projects.configurationSpringRateLimit)
    api(projects.springWebRateLimit)
    api(projects.springWebfluxRateLimit)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.webflux)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.bucket4j.core)
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.web)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
