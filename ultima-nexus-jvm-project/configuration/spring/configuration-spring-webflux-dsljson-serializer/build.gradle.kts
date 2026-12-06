plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Auto-Configuration - DSL-JSON codec setup for Spring WebFlux."

dependencies {
    api(projects.configurationSpringDsljsonSerializer)
    api(projects.dsljsonSerializer)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.webflux)
    implementation(projects.springWebDsljsonSerializer)
    implementation(projects.springWebfluxDsljsonSerializer)
    implementation(libs.spring.web)
    runtimeOnly(libs.dsl.json)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.boot)
}
