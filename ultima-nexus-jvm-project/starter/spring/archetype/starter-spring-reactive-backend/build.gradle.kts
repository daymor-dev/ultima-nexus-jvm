plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Archetype - REACTIVE BACKEND: an opinionated, backend-only non-blocking stack " +
        "(Spring WebFlux + R2DBC + reactive serialization) with security, validation, and CORS pre-wired. " +
        "One dependency for a full reactive REST backend; no frontend."

dependencies {
    api(projects.starterSpringReactive)
    api(projects.starterSpringApiFeatureFlagReactive)
    api(projects.configurationSpringCors)
    api(projects.configurationSpringGrpcSecurity)
    api(projects.configurationSpringSecurity)
    api(projects.configurationSpringSecurityFilterChain)
    api(projects.configurationSpringValidation)
    api(projects.configurationSpringWebFluxPath)
    api(libs.jsr305)
    runtimeOnly(libs.postgresql)
}
