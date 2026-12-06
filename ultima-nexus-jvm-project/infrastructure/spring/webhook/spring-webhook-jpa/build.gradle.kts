plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractWebhook)
    api(projects.springWebhook)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.spring.jdbc)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.spring.beans)
    api(libs.spring.jdbc)
    api(libs.spring.tx)
    implementation(libs.spring.boot.jdbc)
    implementation(libs.spring.boot.sql)
    compileOnly(libs.spotbugs.annotations)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Relational managed-webhook store: the JdbcWebhookSubscriptionStore holding " +
        "the endpoints external consumers registered, the JdbcWebhookDeliveryStore recording every delivery and " +
        "claiming the due ones with SKIP LOCKED so several instances drain without sending twice, and the " +
        "initializer provisioning both tables at startup over the application's data source."
