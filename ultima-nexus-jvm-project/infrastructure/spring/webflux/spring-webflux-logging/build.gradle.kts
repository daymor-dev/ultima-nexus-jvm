plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring WebFlux Logging - Reactive WebFilters that carry the request id and the acting " +
        "principal in the Reactor context and restore them into MDC across thread hops, so a non-blocking request " +
        "logs as one story under one identity."

dependencies {
    api(projects.applicationContractSecurity)
    api(libs.micrometer.context.propagation)
    api(libs.reactor.core)
    api(libs.spring.core)
    api(libs.spring.web)
    implementation(projects.applicationContractLogging)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.context)
}
