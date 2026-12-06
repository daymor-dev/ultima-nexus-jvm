plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Spring Data JDBC persistence runtime: the JdbcQueryExecutor that translates " +
        "the framework-agnostic FilterRequest and FindAllQuery into a Spring Data Query with offset or keyset " +
        "pagination over JdbcAggregateTemplate, so a generated JDBC output adapter stays thin and the application's " +
        "ports stay free of any ORM shape."

dependencies {
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(projects.relationalPersistence)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.spring.beans)
    "integrationTestImplementation"(libs.spring.boot)
    "integrationTestImplementation"(libs.spring.boot.jdbc.test)
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.spring.context)
    "integrationTestImplementation"(libs.spring.tx)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestRuntimeOnly"(libs.spring.boot.starter.data.jdbc)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.spring.data.jdbc)
    api(libs.spring.data.relational)
    api(libs.spring.jdbc)
    implementation(projects.annotationJvm)
    implementation(projects.applicationException)
    implementation(libs.spring.core)
    implementation(libs.spring.data.commons)
    implementation(libs.spring.tx)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

dependencyAnalysis {
    issues {
        onCompileOnly {
            exclude("org.springframework.boot:spring-boot-jdbc-test")
        }
    }
}
