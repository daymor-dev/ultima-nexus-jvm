plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.lombok)
}

description = "Ultima Nexus JVM Spring Web - DSL-JSON HttpMessageConverter integration " + "for high-performance I/O."

dependencies {
    api(projects.dsljsonSerializer)
    api(libs.dsl.json)
    api(libs.spring.web)
    implementation(projects.adapterSerializer)
    implementation(libs.spring.core)

    allTestRuntimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
}
