plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Blocking expiry purge: the JdbcExpiryPurger that deletes the expired rows of " +
        "an @Expires entity in bounded, keyed batches over a Spring JdbcClient, so the JPA, Spring Data JDBC and jOOQ " +
        "stacks share one purge that never deletes an unexpired row and never runs unbounded."

dependencies {
    api(projects.applicationContractSchedule)
    api(libs.spring.jdbc)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.h2)
}
