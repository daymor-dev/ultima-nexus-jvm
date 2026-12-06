plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Relational ledger behind @StoreFile(dedupe = CHECKSUM): the " +
        "JdbcContentBlobs that counts, per content checksum, the files sharing one stored object, with a unique key " +
        "on the checksum deciding which of two concurrent uploads of the same bytes keeps its object."

dependencies {
    "integrationTestImplementation"(projects.fileStorageLocal)
    api(projects.applicationContractFile)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.spring.beans)
    "integrationTestImplementation"(libs.spring.boot.jdbc.test)
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.spring.context)
    "integrationTestImplementation"(libs.spring.tx)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestRuntimeOnly"(libs.spring.boot.starter.data.jdbc)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.spring.jdbc)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
