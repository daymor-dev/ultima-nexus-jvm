plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Transactional outbox event backend: EventOutboxPublisher persists each domain " +
        "event to the un_event_outbox table inside the write transaction, and a scheduled OutboxRelay forwards " +
        "unprocessed rows to the delegate broker and marks them processed for at-least-once delivery."

dependencies {
    "integrationTestImplementation"(projects.adapterSerializer)
    "integrationTestImplementation"(projects.eventPublisherBroker)
    api(projects.applicationContractEvent)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.spring.jdbc)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.spring.beans)
    api(libs.spring.boot.sql)
    api(libs.spring.jdbc)
    api(libs.spring.tx)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
