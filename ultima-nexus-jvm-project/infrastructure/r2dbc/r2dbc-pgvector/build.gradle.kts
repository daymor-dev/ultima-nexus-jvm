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
    api(projects.r2dbcStartup)
    "allTestRuntimeOnly"(libs.micrometer.observation)
    "allTestRuntimeOnly"(libs.spring.boot)
    "functionalTestRuntimeOnly"(libs.micrometer.observation)
    "functionalTestRuntimeOnly"(libs.spring.boot)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.reactive.streams)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.micrometer.observation)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.spring.boot)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    "performanceTestRuntimeOnly"(libs.micrometer.observation)
    "performanceTestRuntimeOnly"(libs.spring.boot)
    api(libs.r2dbc.spi)
    api(libs.spring.beans)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    implementation(libs.spring.r2dbc)
    implementation(libs.spring.tx)
    runtimeOnly(libs.micrometer.observation)
    runtimeOnly(libs.spring.boot)

    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive pgvector store: the R2dbcPgVectorStore keeping embeddings in a " +
        "PostgreSQL vector(N) column over DatabaseClient without blocking, ranking by cosine, Euclidean or " +
        "inner-product distance with an optional HNSW or IVFFlat index, keeping the embedding model with every row " +
        "so vectors of different models are never compared, plus the " +
        "initializer provisioning the extension, table and index over the reactive connection factory."
