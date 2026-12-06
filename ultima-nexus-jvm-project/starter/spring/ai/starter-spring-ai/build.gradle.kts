plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Pre-wires Spring AI as the @CallAi backend: pulls in the framework's AI " +
        "auto-configuration and the Spring AI BOM so the generated AI output adapters get a ChatClient-backed " +
        "completion / structured port, an embedding port, and a vector-store port. Application adds its chosen " +
        "spring-ai-starter-model-<provider> (and configures spring.ai.<provider>.*) and uses @CallAi on entities."

dependencies {
    api(platform(libs.spring.ai.bom))
    api(projects.configurationSpringAi)
}
