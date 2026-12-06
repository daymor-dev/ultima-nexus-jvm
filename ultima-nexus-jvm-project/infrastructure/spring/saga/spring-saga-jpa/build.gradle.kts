plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractSaga)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.spring.jdbc)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.spring.beans)
    api(libs.spring.core)
    api(libs.spring.jdbc)
    api(libs.spring.tx)
    implementation(libs.spring.boot.jdbc)
    implementation(libs.spring.boot.sql)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Relational saga log: the JdbcSagaLog persisting each saga execution and its " +
        "per-step outcomes to the shared saga_log table so an interrupted transaction is resumed rather than left " +
        "half-applied, and the initializer provisioning that table at startup."
