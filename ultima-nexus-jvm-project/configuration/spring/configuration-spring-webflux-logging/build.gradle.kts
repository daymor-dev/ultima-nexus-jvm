plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Reactive WebFlux correlation id: registers the WebFilter that carries the " +
        "per-request id on the Reactor context, and the accessor that surfaces it to thread-scoped logging, so a " +
        "non-blocking request logs as one story across every thread it touches. Carries no servlet dependency."

dependencies {
    api(projects.applicationContractSecurity)
    api(projects.springWebfluxLogging)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(libs.micrometer.context.propagation)
    implementation(libs.reactor.core)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.beans)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.webflux)
}
