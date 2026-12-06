plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Registers the application-wide CORS policy " +
        "(ultima-nexus.cors.*) as a CorsConfigurationSource bean with a runtime toggle."

dependencies {
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.web)
    compileOnly(projects.applicationContractTenancy)
    compileOnly(libs.jakarta.servlet.api)
    runtimeOnly(libs.spring.core)

    testImplementation(projects.applicationContractTenancy)
    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.servlet.api)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.reactor.core)
    testRuntimeOnly(libs.spring.boot)
    testRuntimeOnly(libs.spring.webflux)
}
