plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    "integrationTestImplementation"(projects.accountCore)
    "integrationTestImplementation"(projects.applicationContractNotification)
    "integrationTestRuntimeOnly"(projects.jdbcExpiry)
    "integrationTestRuntimeOnly"(projects.r2dbcExpiry)
    api(projects.applicationContractAccount)
    api(projects.applicationContractSchedule)
    api(projects.applicationContractSecurity)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.nimbus.jose.jwt)
    "integrationTestImplementation"(libs.r2dbc.spi)
    "integrationTestImplementation"(libs.reactive.streams)
    "integrationTestImplementation"(libs.reactor.core)
    "integrationTestImplementation"(libs.spring.jdbc)
    "integrationTestImplementation"(libs.spring.r2dbc)
    "integrationTestImplementation"(libs.spring.security.oauth2.jose)
    "integrationTestImplementation"(libs.spring.tx)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    compileOnly(projects.jdbcExpiry)
    compileOnly(projects.r2dbcExpiry)
    compileOnly(libs.r2dbc.spi)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spotbugs.annotations)
    compileOnly(libs.spring.jdbc)
    compileOnly(libs.spring.r2dbc)
    compileOnly(libs.spring.tx)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Local account stores: the JDBC and R2DBC implementations of the account " +
        "directory, sign-in state, sign-in session, refresh-token, one-time-code and federated-link ports over the " +
        "module's tables, with single-statement atomic counters and conditional updates (the rotation claim, the " +
        "one-time code redemption, the password-hash replacement), the expiry purges of the refresh-token, " +
        "one-time-code and hand-off-code tables, and the idempotent schema script the framework migration chain " +
        "ships as the account table id."
