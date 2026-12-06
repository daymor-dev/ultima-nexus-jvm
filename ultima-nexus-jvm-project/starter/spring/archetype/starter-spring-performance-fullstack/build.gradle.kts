plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Archetype - PERFORMANCE FULLSTACK: the performance backend (non-blocking WebFlux + " +
        "R2DBC with reflection-free DSL-JSON serialization) plus a generated frontend (Vaadin full + htmx " +
        "partial). One dependency for the highest-throughput full web application the framework offers."

dependencies {
    api(projects.starterSpringPerformanceBackend)
    api(projects.configurationSpringFrontend)
}
