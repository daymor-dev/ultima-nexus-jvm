plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Serialization over DSL-JSON: a compile-time, reflection-free JSON stack that " +
        "replaces the default Jackson message conversion. Its converter is consulted ahead of Jackson, so adding " +
        "this starter switches JSON serialization to DSL-JSON with Jackson kept only as a fallback; the generated " +
        "DTOs carry compile-time converters automatically, so the request/response path runs without reflection."

dependencies {
    api(projects.starterSpringBase)
    api(projects.configurationSpringWebMvcDsljsonSerializer)
    api(projects.configurationSpringDsljsonPatch)
    api(projects.configurationSpringDsljsonPagination)
}
