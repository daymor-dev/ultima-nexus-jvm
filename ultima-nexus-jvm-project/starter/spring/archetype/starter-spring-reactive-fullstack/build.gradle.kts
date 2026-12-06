plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Archetype - REACTIVE FULLSTACK: the reactive backend plus a generated frontend " +
        "(Vaadin full + htmx partial). One dependency for a full reactive web application."

dependencies {
    api(projects.starterSpringReactiveBackend)
    api(projects.configurationSpringFrontend)
}
