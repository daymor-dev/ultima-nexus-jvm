plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Selects the domain-event delivery backend from " +
        "ultima-nexus.events.backend: the in-process Spring publisher (default), the transactional outbox, Kafka, or " +
        "RabbitMQ. The serialized payload reuses the application's chosen serializer through the EventMessageMapper."

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractTenancy)
    api(projects.configurationSpringEvent)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(projects.adapterSerializer)
    implementation(projects.eventPublisherBroker)
    compileOnly(projects.eventOutbox)
    compileOnly(projects.eventPublisherKafka)
    compileOnly(projects.eventPublisherRabbitmq)
    compileOnly(projects.springHealth)
    compileOnly(libs.spring.jdbc)
    compileOnly(libs.spring.kafka)
    compileOnly(libs.spring.rabbit)
    compileOnly(libs.spring.tx)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.core)

    testImplementation(projects.eventOutbox)
    testImplementation(projects.eventPublisherKafka)
    testImplementation(projects.eventPublisherRabbitmq)
    testImplementation(projects.springHealth)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot.sql)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.kafka)
    testImplementation(libs.spring.rabbit)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
