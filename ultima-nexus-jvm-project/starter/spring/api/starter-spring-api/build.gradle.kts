plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - API family: aggregates the API-surface leaves (OpenAPI 3.1 spec + Swagger UI, " +
        "Bucket4j rate limiting, and feature flags) so a consumer adopts the documented, rate-limited, " +
        "flag-gated REST-API surface with one dependency."

dependencies {
    api(projects.starterSpringApiFeatureFlag)
    api(projects.starterSpringApiOpenapi)
    api(projects.starterSpringApiRateLimit)
}
