plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Message-driven input: registers the default InboundEventMessageMapper so " +
        "generated message consumers rebuild models through the application's chosen serializer. The consumers bind " +
        "to a broker through Spring Cloud Stream, so Kafka or RabbitMQ is a runtime binder choice."

dependencies {
    api(projects.adapterSerializer)
    api(projects.applicationContractEvent)
    api(projects.eventConsumerMessaging)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    runtimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
