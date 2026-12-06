plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring Tenancy Reactive - Reactive tenant propagation: WebFilters binding the tenant " +
        "resolved from the request, or from the authenticated caller's token, into the Reactor context and a ThreadLocalAccessor restoring it into the thread-confined " +
        "TenantContext across thread hops, so tenant-scoped behaviour on the reactive stack sees the same " +
        "tenant the servlet stack would."

dependencies {
    "integrationTestImplementation"(projects.applicationException)
    api(projects.applicationContractTenancy)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.r2dbc.spi)
    "integrationTestImplementation"(libs.reactor.core)
    "integrationTestImplementation"(libs.reactor.test)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.logback.classic)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.micrometer.context.propagation)
    api(libs.r2dbc.spi)
    api(libs.reactive.streams)
    api(libs.reactor.core)
    api(libs.spring.web)
    implementation(projects.reactorFlow)
    implementation(libs.slf4j.api)
    implementation(libs.spring.core)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(projects.applicationException)
    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.spring.context)
}
