plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - jOOQ persistence runtime: the JooqQueryExecutor and JooqConditionFactory that " +
        "translate the framework-agnostic FilterRequest and FindAllQuery into jOOQ Condition and offset / keyset-cursor " +
        "pagination, so a generated jOOQ output adapter stays thin."

dependencies {
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    api(projects.applicationContractTenancy)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.postgresql)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.logback.classic)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.jooq)
    implementation(projects.annotationJvm)
    implementation(projects.applicationException)
    compileOnly(libs.jakarta.xml.bind.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.xml.bind.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("jakarta.xml.bind:jakarta.xml.bind-api")
        }
    }
}
