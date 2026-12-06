plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Event family: aggregates every domain-event delivery backend leaf (Kafka and " +
        "RabbitMQ) so a consumer adopts the whole event-publishing capability with one dependency and selects the " +
        "active backend via ultima-nexus.events.backend at runtime."

dependencies {
    api(projects.starterSpringEventKafka)
    api(projects.starterSpringEventRabbitmq)
}
