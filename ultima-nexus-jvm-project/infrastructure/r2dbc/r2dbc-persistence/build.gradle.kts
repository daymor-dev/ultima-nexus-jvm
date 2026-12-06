plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - R2DBC reactive persistence runtime: the R2dbcQueryExecutor and " +
        "R2dbcCriteriaFactory that translate the framework-agnostic FilterRequest and FindAllQuery into a Spring Data " +
        "Criteria and offset pagination over R2dbcEntityTemplate, plus the R2dbcAggregateExecutor behind the grouped " +
        "aggregate surface, so a generated reactive R2DBC output adapter stays thin and the application's reactive " +
        "ports stay free of any ORM shape."

dependencies {
    "integrationTestImplementation"(projects.annotationJvm)
    "integrationTestImplementation"(projects.applicationException)
    api(projects.applicationContractFile)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    api(projects.relationalPersistence)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.r2dbc.spi)
    "integrationTestImplementation"(libs.reactive.streams)
    "integrationTestImplementation"(libs.reactor.test)
    "integrationTestImplementation"(libs.spring.beans)
    "integrationTestImplementation"(libs.spring.boot.autoconfigure)
    "integrationTestImplementation"(libs.spring.boot.data.r2dbc.test)
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.spring.context)
    "integrationTestImplementation"(libs.spring.r2dbc)
    "integrationTestImplementation"(libs.spring.tx)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.log4j.api)
    "integrationTestRuntimeOnly"(libs.log4j.to.slf4j)
    "integrationTestRuntimeOnly"(libs.logback.classic)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.spring.boot)
    "integrationTestRuntimeOnly"(libs.spring.boot.starter.data.r2dbc)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    "integrationTestRuntimeOnly"(libs.testcontainers.r2dbc)
    api(libs.reactor.core)
    api(libs.spring.data.r2dbc)
    api(libs.spring.data.relational)
    api(libs.spring.r2dbc)
    implementation(projects.applicationException)
    implementation(projects.applicationPortOutputReactive)
    implementation(projects.domainIdentifiable)
    implementation(projects.reactorFlow)
    implementation(libs.r2dbc.spi)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)
    implementation(libs.spring.core)
    implementation(libs.spring.data.commons)
    implementation(libs.spring.tx)

    testImplementation(projects.annotationJvm)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

dependencyAnalysis {
    issues {
        onCompileOnly {
            exclude("org.springframework.boot:spring-boot-data-r2dbc-test")
        }
    }
}
