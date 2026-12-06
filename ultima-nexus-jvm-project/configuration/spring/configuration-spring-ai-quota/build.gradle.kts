plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.aiQuota)
    "allTestRuntimeOnly"(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(projects.applicationContractAi)
    implementation(projects.r2dbcStartup)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    implementation(libs.slf4j.api)
    implementation(libs.spring.core)
    compileOnly(projects.applicationContractJob)
    compileOnly(projects.r2dbcAiQuota)
    compileOnly(libs.r2dbc.spi)
    compileOnly(libs.spring.r2dbc)
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.applicationContractJob)
    testImplementation(projects.configurationSpringAi)
    testImplementation(projects.r2dbcAiQuota)
    testImplementation(projects.r2dbcJob)
    testImplementation(projects.springJob)
    testImplementation(libs.assertj.core)
    testImplementation(libs.micrometer.observation)
    testImplementation(libs.mockito.core)
    testImplementation(libs.r2dbc.spi)
    testImplementation(libs.spring.ai.client.chat)
    testImplementation(libs.spring.ai.commons)
    testImplementation(libs.spring.ai.model)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Configuration - Opt-in AI quota governor wiring: with ultima-nexus.ai.quota.enabled=true it " +
        "governs the application's AiCompletionPort / AiStructuredPort / EmbeddingPort beans by wrapping them in " +
        "governed ports, provisions an R2DBC usage ledger when a connection factory exists (in-memory otherwise), " +
        "and publishes the AiQuotaGovernor whose status() the application can expose."
