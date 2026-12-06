plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Archetype - PERFORMANCE BACKEND: a backend-only stack assembled from the fastest " +
        "option at every layer — non-blocking WebFlux + R2DBC over Netty, and reflection-free DSL-JSON " +
        "serialization — with security, validation, and CORS pre-wired. One dependency for the highest-throughput " +
        "REST backend the framework offers; no frontend."

dependencies {
    api(projects.starterSpringReactive)
    api(projects.starterSpringSerializationDsljsonReactive)
    api(projects.starterSpringApiFeatureFlagReactive)
    api(projects.configurationSpringCors)
    api(projects.configurationSpringGrpcSecurity)
    api(projects.configurationSpringSecurity)
    api(projects.configurationSpringSecurityFilterChain)
    api(projects.configurationSpringValidation)
    api(projects.configurationSpringWebFluxPath)
    api(libs.jsr305)
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)
}
