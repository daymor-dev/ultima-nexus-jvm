plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - R2DBC reactive audit-history store: the R2dbcHistoryStore that reads an " +
        "entity's recorded revisions from the shared entity_history table over a reactive DatabaseClient, fulfilling " +
        "the neutral ReactiveHistoryPort so a WebFlux application reads its audit trail without blocking the event " +
        "loop and without a mapped history entity hijacking the application's own repository scanning."

dependencies {
    "integrationTestImplementation"(projects.applicationContractEvent)
    "integrationTestImplementation"(projects.applicationContractHistory)
    "integrationTestImplementation"(projects.applicationContractPagination)
    "integrationTestImplementation"(projects.reactorFlow)
    api(projects.applicationContractEvent)
    api(projects.applicationContractHistory)
    api(projects.applicationContractPagination)
    api(projects.r2dbcStartup)
    api(projects.springHistory)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.r2dbc.spi)
    "integrationTestImplementation"(libs.reactor.core)
    "integrationTestImplementation"(libs.spring.r2dbc)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.logback.classic)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.r2dbc.spi)
    api(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.core)
    api(libs.spring.r2dbc)
    api(libs.spring.tx)
    implementation(projects.domainIdentifiable)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
