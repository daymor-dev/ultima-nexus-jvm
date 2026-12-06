plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Pre-wires RabbitMQ as the domain-event delivery backend: pulls in Spring AMQP, " +
        "Spring Boot's RabbitMQ auto-config, and the framework's RabbitMQ publisher. Application sets " +
        "ultima-nexus.events.backend=rabbitmq and spring.rabbitmq.* and uses @Events on entities."

dependencies {
    api(projects.eventPublisherRabbitmq)
    api(projects.starterSpringBase)
    api(libs.spring.boot.amqp)
    api(libs.spring.rabbit)
}
