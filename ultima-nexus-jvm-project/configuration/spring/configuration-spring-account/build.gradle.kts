plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

dependencies {
    api(projects.accountStore)
    api(projects.applicationContractAccount)
    api(projects.applicationContractSecurity)
    api(projects.configurationSpringSecurityFilterChain)
    api(projects.configurationSpringWebPath)
    api(projects.webAccount)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(projects.accountCore)
    implementation(projects.applicationContractNotification)
    implementation(projects.applicationContractSchedule)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    implementation(libs.spring.boot.sql)
    implementation(libs.spring.security.oauth2.jose)
    compileOnly(projects.springWebRateLimit)
    compileOnly(projects.webAccountFlux)
    compileOnly(projects.webAccountMvc)
    compileOnly(libs.spring.jdbc)
    compileOnly(libs.spring.r2dbc)
    compileOnly(libs.spring.tx)

    testImplementation(projects.springWebRateLimit)
    testImplementation(projects.webAccountFlux)
    testImplementation(projects.webAccountMvc)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.jdbc)
    testImplementation(libs.spring.r2dbc)
    testImplementation(libs.spring.tx)
    testRuntimeOnly(projects.jdbcExpiry)
    testRuntimeOnly(projects.r2dbcExpiry)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.spring.webflux)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Local account auto-config: exposes the ultima-nexus.account.* properties, " +
        "wires the sign-in, session, credential and federated-link services over the JDBC or R2DBC stores of the " +
        "web stack, makes the framework's JWT decoder compare the ver claim of every access token, mounts the " +
        "account routes with their open paths, their own cross-site defence and a per-address rate limit, " +
        "registers the purge of expired tokens, creates the first administrator once the database is initialized, " +
        "and fails start-up naming the signing secret, mail transport, database client or scheduling port it lacks."
