plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the relational TransitionHistoryPort backend for " +
        "@StateMachine(history = true), backing off when the application supplies its own audit-trail port."

dependencies {
    api(projects.applicationContractStatemachine)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.jdbc)
    implementation(projects.springStatemachineHistory)
    compileOnly(projects.reactorFlow)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spring.r2dbc)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.r2dbc)
    testRuntimeOnly(libs.reactor.core)
}
