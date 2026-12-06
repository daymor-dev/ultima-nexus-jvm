plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Archetype - CLASSIC FULLSTACK: the classic backend plus a generated frontend " +
        "(Vaadin full + htmx partial). One dependency for a full classic web application."

dependencies {
    api(projects.starterSpringClassicBackend)
    api(projects.configurationSpringFrontend)
}
