plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Auto-Configuration - DSL-JSON message converter setup for Spring Web."

dependencies {
    api(projects.configurationSpringDsljsonSerializer)
    api(projects.dsljsonSerializer)
    api(projects.springWebDsljsonSerializer)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(libs.spring.web)
    runtimeOnly(libs.dsl.json)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.logback.classic)
}
