plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Filter runtime properties wiring (criterion-list cap, IN-clause cardinality cap), aggregate-executor and filtered-write holder bridges to Spring's EntityManagerFactory."

dependencies {
    api(projects.springDataFilter)
    api(libs.jakarta.persistence.api)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    runtimeOnly(libs.spring.web)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.logback.classic)
}
