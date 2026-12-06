plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Relational persistence runtime shared by the blocking JDBC and reactive " +
        "R2DBC backends: the RelationalCriteriaFactory and RelationalKeysetCriteriaFactory that translate the " +
        "framework-agnostic FilterRequest and cursor keyset into a Spring Data Criteria, so both backends' query " +
        "executors stay thin and neither owns a private copy of the translation."

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    api(libs.spring.core)
    api(libs.spring.data.commons)
    api(libs.spring.data.relational)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
