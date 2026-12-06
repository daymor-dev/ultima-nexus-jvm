plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.aiEmbeddingIndexer)
    api(projects.aiQuota)
    api(projects.applicationContractAi)
    api(projects.applicationContractEmbedding)
    api(projects.applicationContractJob)
    api(projects.applicationContractSchedule)
    api(projects.applicationContractTenancy)
    api(projects.configurationSpringAdmin)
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
    compileOnly(libs.spring.webflux)
    runtimeOnly(libs.spring.core)

    testImplementation(projects.configurationSpringJobR2dbc)
    testImplementation(projects.dsljsonSerializer)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.r2dbc.spi)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.security.core)
    testRuntimeOnly(libs.dsl.json)
    testRuntimeOnly(libs.jakarta.servlet.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.test)
    testRuntimeOnly(libs.spring.webflux)
    testRuntimeOnly(libs.spring.webmvc)
}

description =
    "Ultima Nexus JVM Configuration - Opt-in wiring of the embedding indexer: with " +
        "ultima-nexus.ai.embedding-indexer.enabled=true, an EmbeddingSource bean, the reactive vector store and its " +
        "catalog and the reactive job queue, it publishes the indexer, the batch job handler, a sweep schedule per " +
        "collection and, when ultima-nexus.ai.embedding-indexer.admin.role names a role, the role-gated status and " +
        "run-now routes."
