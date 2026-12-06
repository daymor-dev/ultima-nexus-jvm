plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Embedding indexer: keeps the vectors of a collection in step with its rows. " +
        "It finds the new, changed and missing rows an EmbeddingSource lists, queues them in bounded batches on the " +
        "durable job queue within the AI embedding quota, embeds them through the vector store, removes the vectors " +
        "of rows that are gone, counts only live rows and is safe to run twice."

dependencies {
    "integrationTestImplementation"(projects.r2dbcPgvector)
    api(projects.aiQuota)
    api(projects.applicationContractAi)
    api(projects.applicationContractEmbedding)
    api(projects.applicationContractJob)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.mockito.core)
    "integrationTestImplementation"(libs.r2dbc.spi)
    "integrationTestImplementation"(libs.spring.r2dbc)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.micrometer.observation)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.spring.boot)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.reactor.core)
    implementation(projects.applicationContractTenancy)
    implementation(projects.applicationException)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
