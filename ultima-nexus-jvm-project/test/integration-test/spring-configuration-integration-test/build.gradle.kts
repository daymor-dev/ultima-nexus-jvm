plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Spring auto-configuration integration" + " test interfaces."

dependencies {
    api(libs.junit.jupiter.api)
    api(libs.spring.boot.test)
    api(libs.spring.context)
    implementation(projects.adapterSerializer)
    implementation(projects.configurationSpringJacksonSerializer)
    implementation(libs.assertj.core)
    implementation(libs.jackson3.databind)
    implementation(libs.spring.boot)
    implementation(libs.spring.boot.autoconfigure)
    implementation(libs.spring.webmvc)
    compileOnly(projects.configurationSpringDsljsonPagination)
    compileOnly(projects.configurationSpringDsljsonSerializer)
    compileOnly(projects.configurationSpringWebDsljsonSerializer)
    compileOnly(projects.configurationSpringWebMvcDsljsonSerializer)
    compileOnly(projects.dsljsonSerializer)
    compileOnly(projects.springWebDsljsonSerializer)
    compileOnly(libs.dsl.json)
    compileOnly(libs.jspecify)
}
