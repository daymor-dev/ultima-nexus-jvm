plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractHistory)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(projects.r2dbcHistory)
    api(projects.springHistory)
    api(libs.jackson3.databind)
    api(libs.jakarta.validation.api)
    api(libs.r2dbc.spi)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.r2dbc)
    implementation(projects.applicationContractPagination)
    implementation(projects.r2dbcStartup)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Configuration - Reactive R2DBC audit-history auto-configuration: wires the R2dbcHistoryStore, " +
        "the reactive recording bridge appending one revision per committed reactive write, the schema initializer " +
        "provisioning the shared entity_history table, and the disclosing reactive read port applying the caller's " +
        "field restrictions to every revision — so a WebFlux application records and reads its audit trail with no " +
        "hand-wiring."
