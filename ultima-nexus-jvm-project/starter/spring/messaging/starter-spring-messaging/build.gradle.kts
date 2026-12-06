plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Messaging family: aggregates every message-driven input binder leaf (Kafka and " +
        "RabbitMQ) so a consumer adopts the whole messaging-input capability with one dependency and selects the " +
        "active binder via the Spring Cloud Stream destinations at runtime."

dependencies {
    api(projects.starterSpringMessagingKafka)
    api(projects.starterSpringMessagingRabbitmq)
}
