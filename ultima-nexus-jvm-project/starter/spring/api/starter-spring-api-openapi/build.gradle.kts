plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Pre-wires the framework's OpenAPI 3.1 surface: pulls in " +
        "springdoc-openapi-starter-webmvc-ui (drags in Swagger Core + Swagger UI + spec serving on /v3/api-docs) and the " +
        "framework's OpenAPI auto-config. Application adds this starter and gets a complete spec out of the box, with the " +
        "framework's @Tag emission already on every generated controller; the ultima-nexus.openapi.* properties tune the " +
        "info block."

dependencies {
    api(projects.configurationSpringDeprecation)
    api(projects.configurationSpringMvcIdempotency)
    api(projects.configurationSpringOpenapi)
    api(projects.springWebMvcDeprecation)
    api(projects.springWebMvcIdempotency)
    api(projects.starterSpringBase)
    api(libs.springdoc.openapi.starter.webmvc.ui)
}
