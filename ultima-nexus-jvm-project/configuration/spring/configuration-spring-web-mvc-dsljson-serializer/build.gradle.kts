plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.lombok)
}

description = "Ultima Nexus JVM Auto-Configuration - DSL-JSON message converter setup for Spring MVC."

dependencies {
    "integrationTestImplementation"(projects.springConfigurationIntegrationTest)
    api(projects.configurationSpringWebDsljsonSerializer)
    api(projects.springWebDsljsonSerializer)
    "integrationTestRuntimeOnly"(libs.jakarta.servlet.api)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.web)
    api(libs.spring.webmvc)
    runtimeOnly(libs.dsl.json)
}
