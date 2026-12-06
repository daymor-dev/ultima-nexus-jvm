plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Reactive bulk wiring: registers the item-validation advice of the " +
        "reactive bulk endpoints on top of the stack-neutral bulk core (properties, Prefer parser, safety " +
        "validator, response encoder)."

dependencies {
    api(projects.configurationSpringBulkCore)
    api(projects.springWebBulk)
    api(projects.springWebfluxBulk)
    api(libs.jakarta.validation.api)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.webflux)
    runtimeOnly(libs.spring.web)

    testImplementation(projects.applicationContractBulk)
    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
