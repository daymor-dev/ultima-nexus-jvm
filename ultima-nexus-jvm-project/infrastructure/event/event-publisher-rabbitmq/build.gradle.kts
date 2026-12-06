plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - RabbitMQ event backend: RabbitEventPublisher fulfils the EventPublisherPort by " +
        "flattening each domain event to the shared EventMessage shape and sending it through Spring Boot's " +
        "auto-configured RabbitTemplate, routed to a configurable exchange with an entity-type.change routing key."

dependencies {
    "integrationTestImplementation"(projects.adapterSerializer)
    "integrationTestImplementation"(projects.eventPublisherBroker)
    api(projects.applicationContractEvent)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.awaitility)
    "integrationTestImplementation"(libs.spring.amqp)
    "integrationTestImplementation"(libs.spring.beans)
    "integrationTestImplementation"(libs.spring.boot.autoconfigure)
    "integrationTestImplementation"(libs.spring.boot.test)
    "integrationTestImplementation"(libs.spring.boot.testcontainers)
    "integrationTestImplementation"(libs.spring.context)
    "integrationTestImplementation"(libs.spring.rabbit)
    "integrationTestImplementation"(libs.testcontainers.rabbitmq)
    "integrationTestRuntimeOnly"(libs.spring.boot)
    "integrationTestRuntimeOnly"(libs.spring.boot.amqp)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.spring.rabbit)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
