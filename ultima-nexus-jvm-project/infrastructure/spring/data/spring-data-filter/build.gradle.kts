plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring Data - Filter-aware repository fragments: FilterRequest-to-Specification reads plus predicate-driven bulk writes."

dependencies {
    api(projects.applicationContractBulk)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractPatch)
    api(projects.applicationContractSecurity)
    api(projects.applicationPortOutputFilter)
    api(projects.domainIdentifiable)
    api(projects.springDataPagination)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.postgresql)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.logback.classic)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.hibernate.core)
    api(libs.jakarta.persistence.api)
    api(libs.spring.data.commons)
    api(libs.spring.data.jpa)
    implementation(projects.annotationJvm)
    implementation(projects.applicationException)
    implementation(libs.spring.core)
    implementation(libs.spring.orm)
    implementation(libs.spring.tx)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jspecify)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
