plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Reactive WebFlux pagination: registers the framework's reactive " +
        "page-request argument resolver so a WebFlux controller can declare a FindAllQuery parameter and receive " +
        "the request's pagination, ordering, and fetch plan. Carries no servlet dependency, so a reactive " +
        "application never has Spring MVC pulled onto its classpath."

dependencies {
    api(projects.applicationContractPagination)
    api(projects.springWebPagination)
    api(projects.springWebfluxPagination)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.webflux)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.reactor.core)
}
