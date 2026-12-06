plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Relational TransitionHistoryPort implementation: appends one audit row per " +
        "committed lifecycle transition to a shared transition_history table via JdbcTemplate, the default backend " +
        "for @StateMachine(history = true), and its R2DBC peer that writes in the transition's reactive transaction."

dependencies {
    api(projects.applicationContractStatemachine)
    api(libs.spring.jdbc)
    compileOnly(projects.reactorFlow)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spotbugs.annotations)
    compileOnly(libs.spring.r2dbc)

    testImplementation(projects.reactorFlow)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.r2dbc.spi)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.r2dbc)
    testImplementation(libs.spring.tx)
    testRuntimeOnly(libs.r2dbc.h2)
}
