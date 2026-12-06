plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Auto-Configuration - Registers Jackson serializer beans for Spring Boot."

dependencies {
    api(projects.adapterSerializer)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    api(libs.jackson3.databind)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.jackson)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(projects.annotationJvm)
    implementation(projects.jacksonSerializer)
    compileOnly(libs.spring.data.jdbc)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.data.jdbc)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.logback.classic)
}
