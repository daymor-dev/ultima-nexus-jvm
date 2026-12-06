plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Pre-wires RabbitMQ as the message-driven input binder: pulls in Spring Cloud Stream " +
        "and its RabbitMQ binder so the generated message consumers bind to RabbitMQ destinations. Application names " +
        "the bound functions in spring.cloud.function.definition, sets the Rabbit binder destinations, and uses " +
        "@ExposeMessaging on entities."

dependencies {
    api(platform(libs.spring.cloud.dependencies))
    api(projects.configurationSpringMessaging)
    api(projects.starterSpringBase)
    api(libs.spring.cloud.stream)
    api(libs.spring.cloud.stream.binder.rabbit)
}
