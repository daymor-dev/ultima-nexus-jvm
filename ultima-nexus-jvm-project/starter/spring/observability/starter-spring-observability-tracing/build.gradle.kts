plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Opt-in distributed tracing: pulls in the OpenTelemetry bridge so Micrometer " +
        "Tracing and Spring Boot place traceId / spanId into MDC automatically, and the framework's tracing " +
        "auto-config that binds the authenticated principal as the ECS user.name MDC field. Application adds " +
        "this starter, sets management.tracing.* as needed, and every log record carries trace, span, request, " +
        "and user correlation."

dependencies {
    api(projects.configurationSpringLogging)
    api(projects.starterSpringBase)
    api(libs.spring.boot.starter.opentelemetry)
}
