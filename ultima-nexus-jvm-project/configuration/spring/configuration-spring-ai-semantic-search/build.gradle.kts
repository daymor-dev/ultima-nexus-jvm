plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.applicationContractAi)
    api(projects.configurationSpringAiPgvector)
    api(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.web)
    implementation(projects.applicationContractTenancy)
    implementation(projects.applicationException)
    implementation(projects.pgvectorCore)
    implementation(projects.reactorFlow)
    implementation(libs.caffeine)
    implementation(libs.reactive.streams)
    compileOnly(libs.spring.webflux)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.jackson3.databind)
    testRuntimeOnly(libs.jakarta.servlet.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.spring.webflux)
    testRuntimeOnly(libs.spring.webmvc)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Opt-in semantic-search endpoint from ultima-nexus.ai.semantic-search.*: " +
        "GET /{collection}/semantic-search?q=&limit= for every SemanticCollection bean, on Spring MVC and WebFlux. " +
        "The query is embedded through the governed embedding port, its vector is kept in a bounded TTL cache keyed " +
        "by model, tenant and normalised text, the pgvector ranking applies the caller's scope inside the caller's " +
        "tenant for a tenant-scoped collection, and an unavailable AI, an " +
        "exhausted quota or an empty index is a typed answer."
