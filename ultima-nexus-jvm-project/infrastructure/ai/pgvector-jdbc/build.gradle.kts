plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractAi)
    api(projects.pgvectorCore)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.postgresql)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.spring.beans)
    implementation(libs.spring.jdbc)
    implementation(libs.spring.tx)

    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Blocking pgvector store: the JdbcPgVectorStore keeping embeddings in a " +
        "PostgreSQL vector(N) column through any DataSource, so JPA, jOOQ and plain JDBC applications share one " +
        "VectorStorePort implementation, with the initializer provisioning the extension, table and index."
