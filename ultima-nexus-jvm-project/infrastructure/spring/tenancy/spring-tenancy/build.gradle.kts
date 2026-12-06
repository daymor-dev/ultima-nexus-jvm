plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Multi-tenancy runtime: a thread-local TenantContext, the once-per-request " +
        "TenantFilter that resolves the tenant from the request (a header) and the ClaimTenantFilter that binds the " +
        "tenant of the authenticated caller's token, each onto the context and logging MDC, " +
        "the Hibernate CurrentTenantIdentifierResolver that scopes row-level persistence to the current tenant, the " +
        "schema-per-tenant connection provider that routes each connection to the tenant's schema, and the adapter " +
        "that publishes the tenant to the cache module's tenant-prefixed key generator."

dependencies {
    "integrationTestImplementation"(projects.applicationException)
    "integrationTestImplementation"(projects.domainIdentifiable)
    "integrationTestImplementation"(projects.springDataWritable)
    api(projects.applicationContractCache)
    api(projects.applicationContractLogging)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.flyway.core)
    "integrationTestImplementation"(libs.hibernate.core)
    "integrationTestImplementation"(libs.jakarta.persistence.api)
    "integrationTestImplementation"(libs.postgresql)
    "integrationTestImplementation"(libs.spring.data.commons)
    "integrationTestImplementation"(libs.spring.data.jpa)
    "integrationTestImplementation"(libs.spring.orm)
    "integrationTestImplementation"(libs.spring.tx)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.flyway.database.postgresql)
    "integrationTestRuntimeOnly"(libs.jackson3.core)
    "integrationTestRuntimeOnly"(libs.jackson3.databind)
    "integrationTestRuntimeOnly"(libs.logback.classic)
    "integrationTestRuntimeOnly"(libs.spring.boot.hibernate)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.jakarta.servlet.api)
    api(libs.micrometer.observation)
    api(libs.spring.beans)
    api(libs.spring.boot.test)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.web)
    implementation(projects.applicationException)
    implementation(libs.slf4j.api)
    compileOnly(libs.flyway.core)
    compileOnly(libs.hibernate.core)
    compileOnly(libs.micrometer.commons)
    compileOnly(libs.spring.boot.hibernate)
    compileOnly(libs.spring.data.commons)

    testImplementation(libs.assertj.core)
    testImplementation(libs.hibernate.core)
    testImplementation(libs.jspecify)
    testImplementation(libs.micrometer.commons)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.data.commons)
    testImplementation(libs.spring.expression)
    testImplementation(libs.spring.test)
    testCompileOnly(libs.spring.boot.hibernate)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.spring.boot)
    testRuntimeOnly(libs.spring.boot.hibernate)
}
