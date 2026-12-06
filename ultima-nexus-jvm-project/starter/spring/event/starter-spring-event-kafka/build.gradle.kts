plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Pre-wires Kafka as the domain-event delivery backend: pulls in Spring for Apache " +
        "Kafka, Spring Boot's Kafka auto-config, and the framework's Kafka publisher. Application sets " +
        "ultima-nexus.events.backend=kafka and spring.kafka.* and uses @Events on entities."

dependencies {
    api(projects.eventPublisherKafka)
    api(projects.starterSpringBase)
    api(libs.spring.boot.kafka)
    api(libs.spring.kafka)
}
