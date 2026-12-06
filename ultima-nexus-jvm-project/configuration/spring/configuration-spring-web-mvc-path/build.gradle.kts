plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Mounts the REST API under a configurable prefix " +
        "(ultima-nexus.web.api-prefix, default /api) via a WebMvcConfigurer applied only to the application's " +
        "own @RestController beans, so the JSON API and the generated frontend (Vaadin at root, htmx under /ui) " +
        "never share a path. The resolved prefix is the single source the security rules and hypermedia links read."

dependencies {
    api(projects.configurationSpringWebPath)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.webmvc)
    implementation(libs.spring.web)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.servlet.api)
    testImplementation(libs.junit.jupiter.api)
    testImplementation(libs.spring.beans)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.web)
}
