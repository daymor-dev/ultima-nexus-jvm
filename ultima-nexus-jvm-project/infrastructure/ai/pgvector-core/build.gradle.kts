plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractAi)
    implementation(libs.jackson3.core)
    implementation(libs.jackson3.databind)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - The shared core of the pgvector store: the table settings (dimension, " +
        "distance metric, index type, embedding model), the idempotent DDL for the extension, table and index, the " +
        "named-parameter statements for upsert, similarity search and delete, and the codec between a document and " +
        "its vector literal and metadata JSON, so the JDBC and R2DBC adapters run identical SQL."
