plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Reactive serialization over DSL-JSON: a compile-time, reflection-free JSON " +
        "stack that replaces Jackson's codecs on Spring WebFlux. Its encoder and decoder are registered as " +
        "custom codecs, so they are consulted ahead of Jackson on both the request and the response path."

dependencies {
    api(projects.configurationSpringWebfluxDsljsonSerializer)
    api(projects.configurationSpringDsljsonPatch)
    api(projects.configurationSpringDsljsonPagination)
}
