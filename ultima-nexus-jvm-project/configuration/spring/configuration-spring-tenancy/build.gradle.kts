plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the multi-tenancy runtime from ultima-nexus.tenancy.*: the " +
        "thread-local TenantContext, the header tenant filter ordered ahead of CORS and security or the claim " +
        "tenant filter placed inside Spring Security's filter chain after authentication, the cache-SPI accessor that activates tenant-scoped cache isolation, the " +
        "gRPC server interceptor that binds each call's tenant when a gRPC server is present, the Hibernate " +
        "row-level resolver and schema-per-tenant connection provider when Hibernate is present, and the observation " +
        "filter that stamps the active tenant as a dimension when Micrometer is present."

dependencies {
    api(projects.applicationContractCache)
    api(projects.applicationContractLogging)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(projects.springTenancy)
    api(libs.micrometer.observation)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(libs.jakarta.servlet.api)
    implementation(libs.spring.web)
    compileOnly(projects.applicationContractEvent)
    compileOnly(projects.grpcServiceSupport)
    compileOnly(projects.springSecurity)
    compileOnly(projects.springTenancyReactive)
    compileOnly(libs.flyway.core)
    compileOnly(libs.grpc.api)
    compileOnly(libs.hibernate.core)
    compileOnly(libs.jakarta.xml.bind.api)
    compileOnly(libs.jooq)
    compileOnly(libs.micrometer.context.propagation)
    compileOnly(libs.r2dbc.spi)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spring.boot.flyway)
    compileOnly(libs.spring.boot.hibernate)
    compileOnly(libs.spring.boot.jooq)
    compileOnly(libs.spring.data.commons)
    compileOnly(libs.spring.grpc.core)
    compileOnly(libs.spring.security.config)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.security.web)
    compileOnly(libs.spring.webflux)
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.applicationContractEvent)
    testImplementation(projects.applicationException)
    testImplementation(projects.grpcServiceSupport)
    testImplementation(projects.reactorFlow)
    testImplementation(projects.springSecurity)
    testImplementation(projects.springTenancyReactive)
    testImplementation(libs.assertj.core)
    testImplementation(libs.grpc.api)
    testImplementation(libs.hibernate.core)
    testImplementation(libs.jooq)
    testImplementation(libs.r2dbc.spi)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.jooq)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.data.commons)
    testImplementation(libs.spring.expression)
    testImplementation(libs.spring.grpc.core)
    testImplementation(libs.spring.security.config)
    testImplementation(libs.spring.security.core)
    testImplementation(libs.spring.security.oauth2.jose)
    testImplementation(libs.spring.security.oauth2.resource.server)
    testImplementation(libs.spring.security.web)
    testImplementation(libs.spring.test)
    testCompileOnly(libs.jakarta.xml.bind.api)
    testRuntimeOnly(libs.flyway.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.micrometer.context.propagation)
    testRuntimeOnly(libs.spring.boot.flyway)
    testRuntimeOnly(libs.spring.boot.hibernate)
    testRuntimeOnly(libs.spring.webflux)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("jakarta.xml.bind:jakarta.xml.bind-api")
        }
    }
}
