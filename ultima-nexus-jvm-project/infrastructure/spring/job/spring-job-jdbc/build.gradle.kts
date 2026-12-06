plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractJob)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.spring.jdbc)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.spring.beans)
    api(libs.spring.jdbc)
    implementation(projects.springJob)
    implementation(libs.spring.boot.jdbc)
    implementation(libs.spring.boot.sql)
}

description =
    "Ultima Nexus JVM Infrastructure - Relational durable background-job store: the JdbcJobStore recording each " +
        "job and every transition it makes as one conditional statement over JdbcClient — idempotent enqueue, " +
        "claim with a lease and FOR UPDATE SKIP LOCKED, compare-and-set completion, backoff retry, give-up, " +
        "restart recovery and supersession — joining the caller's transaction on enqueue, and the initializer " +
        "provisioning the table at startup over the application's data source."
