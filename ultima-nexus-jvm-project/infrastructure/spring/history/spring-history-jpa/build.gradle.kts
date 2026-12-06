plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    "integrationTestImplementation"(projects.applicationContractEvent)
    "integrationTestImplementation"(projects.applicationContractHistory)
    "integrationTestImplementation"(projects.applicationContractPagination)
    api(projects.applicationContractHistory)
    api(projects.applicationContractPagination)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.postgresql)
    "integrationTestImplementation"(libs.spring.jdbc)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.logback.classic)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.spring.beans)
    api(libs.spring.core)
    api(libs.spring.jdbc)
    api(libs.spring.tx)
    implementation(projects.applicationContractEvent)
    implementation(libs.spring.boot.jdbc)
    implementation(libs.spring.boot.sql)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Relational audit-history store: the JdbcHistoryStore fulfilling both the read " +
        "and append-only write history ports over the shared entity_history table, and the initializer provisioning " +
        "that table at startup over the application's data source."
