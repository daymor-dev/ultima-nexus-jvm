plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Pre-wires the framework's OpenAPI 3.1 surface on the reactive stack: pulls in " +
        "springdoc-openapi-starter-webflux-ui (the spec on /v3/api-docs and Swagger UI), the framework's OpenAPI " +
        "auto-config (the ultima-nexus.openapi.* properties) and the WebFilter that emits the RFC 9745 Deprecation, " +
        "RFC 8594 Sunset and RFC 8288 Link headers of a deprecated entity. The WebFlux peer of " +
        "starter-spring-api-openapi: no Spring MVC or Servlet API reaches a reactive application's classpath."

dependencies {
    api(projects.configurationSpringOpenapi)
    api(projects.configurationSpringWebfluxDeprecation)
    api(projects.springWebfluxDeprecation)
    api(projects.starterSpringReactive)
    api(libs.springdoc.openapi.starter.webflux.ui)
}
