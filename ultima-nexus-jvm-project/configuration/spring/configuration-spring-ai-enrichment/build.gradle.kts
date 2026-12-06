plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.aiEnrichment)
    api(projects.aiQuota)
    api(projects.applicationContractAi)
    api(projects.applicationContractEnrichment)
    api(projects.applicationContractEvent)
    api(projects.applicationContractJob)
    api(projects.applicationContractSchedule)
    api(projects.applicationContractTenancy)
    api(projects.configurationSpringAdmin)
    api(projects.springJob)
    "integrationTestImplementation"(libs.h2)
    "integrationTestImplementation"(libs.r2dbc.h2)
    "integrationTestImplementation"(libs.r2dbc.spi)
    "integrationTestImplementation"(libs.spring.jdbc)
    "integrationTestImplementation"(libs.spring.r2dbc)
    "integrationTestImplementation"(libs.spring.tx)
    api(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.web)
    implementation(projects.configurationSpringJob)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)
    compileOnly(libs.micrometer.core)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.tx)
    compileOnly(libs.spring.webflux)
    runtimeOnly(libs.spring.core)

    testImplementation(projects.configurationSpringJobR2dbc)
    testImplementation(projects.dsljsonSerializer)
    testImplementation(libs.assertj.core)
    testImplementation(libs.micrometer.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.r2dbc.spi)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.security.core)
    testCompileOnly(libs.spring.tx)
    testRuntimeOnly(libs.dsl.json)
    testRuntimeOnly(libs.jakarta.servlet.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.test)
    testRuntimeOnly(libs.spring.tx)
    testRuntimeOnly(libs.spring.webflux)
    testRuntimeOnly(libs.spring.webmvc)
}

description =
    "Ultima Nexus JVM Configuration - Opt-in wiring of the background AI enrichment engine: with " +
        "ultima-nexus.ai.enrichment.enabled=true and an EnrichmentSource bean it publishes the engine, the batch job " +
        "handler, a sweep schedule per source, the port that enqueues given rows now, a listener that enqueues a " +
        "row when a generated service creates it for each declared EnrichmentTrigger and, when " +
        "ultima-nexus.ai.enrichment.admin.role names a role, the role-gated run-now and enqueue routes."
