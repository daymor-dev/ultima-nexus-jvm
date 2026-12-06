plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractFeatureflag)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.r2dbc.spi)
    "integrationTestImplementation"(libs.reactive.streams)
    "integrationTestImplementation"(libs.reactor.core)
    "integrationTestImplementation"(libs.spring.jdbc)
    "integrationTestImplementation"(libs.spring.r2dbc)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    compileOnly(libs.r2dbc.spi)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spotbugs.annotations)
    compileOnly(libs.spring.jdbc)
    compileOnly(libs.spring.r2dbc)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Feature-flag override stores: the JdbcFlagStore and R2dbcFlagStore " +
        "persisting the runtime on/off overrides an operator puts over the configured flag defaults in one " +
        "small table, with an idempotent upsert, so a flag can be switched without a restart and every " +
        "instance reads the same state."
