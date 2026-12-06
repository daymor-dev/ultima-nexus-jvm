plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Base infrastructure for Spring endpoint performance benchmarks."

dependencies {
    api(projects.springSecurityFunctionalTest)
    api(libs.jmh.core)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.test)
    implementation(libs.junit.jupiter.api)
    implementation(libs.spring.boot)
    implementation(libs.testcontainers.postgresql)
    compileOnly(libs.jspecify)
    annotationProcessor(libs.jmh.generator.annprocess)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.security.oauth2.jose)
    testImplementation(libs.spring.web)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
