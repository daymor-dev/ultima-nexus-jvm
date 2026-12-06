plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.aiQuota)
    api(projects.r2dbcStartup)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.reactive.streams)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.r2dbc.spi)
    api(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.r2dbc)

    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - R2DBC AI usage ledger: the AiUsageLedger over DatabaseClient counting each " +
        "model's requests and tokens per day with one atomic conditional UPDATE, plus the initializer provisioning " +
        "the ultima_ai_usage table over the reactive connection factory."
