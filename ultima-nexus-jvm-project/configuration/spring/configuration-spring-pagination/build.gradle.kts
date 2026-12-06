plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description = "Ultima Nexus JVM Auto-Configuration - Pagination argument resolver and runtime properties wiring."

dependencies {
    api(projects.applicationContractPagination)
    api(projects.springWebPagination)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.webmvc)
    implementation(libs.spring.web)
    compileOnly(projects.springDataPagination)
    compileOnly(libs.jakarta.persistence.api)

    testImplementation(projects.springDataFilter)
    testImplementation(projects.springDataPagination)
    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.persistence.api)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.jakarta.servlet.api)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.test)
}
