plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Springdoc OpenAPI auto-config: registers an OpenAPI bean " +
        "consuming ultima-nexus.openapi.* properties so springdoc-openapi serves a complete spec on " +
        "/v3/api-docs out of the box, with the framework's @Tag emission already on every generated controller."

dependencies {
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.springdoc.openapi.starter.common)
    api(libs.swagger.models.jakarta)

    testImplementation(projects.springWebMvcDeprecation)
    testImplementation(projects.springWebfluxDeprecation)
    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
}
