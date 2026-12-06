plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.applicationContractAi)
    api(projects.pgvectorCore)
    api(projects.pgvectorJdbc)
    api(projects.r2dbcPgvector)
    api(libs.r2dbc.spi)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.jdbc)
    api(libs.spring.r2dbc)
    implementation(projects.r2dbcStartup)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Opt-in pgvector store from ultima-nexus.ai.pgvector.*: with " +
        "enabled=true, publishes the blocking VectorStorePort over the application's DataSource (JPA, jOOQ or plain " +
        "JDBC) and the ReactiveVectorStorePort over its R2DBC connection factory, and provisions the extension, " +
        "table and index at startup."
