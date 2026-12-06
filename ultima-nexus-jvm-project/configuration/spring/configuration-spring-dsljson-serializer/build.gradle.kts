plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Auto-Configuration - Registers DSL-JSON serializer beans for Spring Boot."

dependencies {
    api(projects.adapterSerializer)
    api(projects.applicationContractSecurity)
    api(projects.dsljsonSerializer)
    api(libs.dsl.json)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    implementation(projects.annotationJvm)
    implementation(projects.dsljsonSecurity)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.logback.classic)
}
