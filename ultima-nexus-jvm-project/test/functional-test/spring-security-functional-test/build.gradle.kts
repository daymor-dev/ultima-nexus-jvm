plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Spring Security functional test interfaces (401/403/CSRF/Bearer JWT) and a stub " +
        "OpenID Connect provider for end-to-end federated sign-in tests."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.test)
    api(libs.spring.context)
    api(libs.spring.security.oauth2.jose)
    api(libs.spring.test)
    implementation(libs.nimbus.jose.jwt)
    implementation(libs.spring.beans)
    implementation(libs.spring.web)
    compileOnly(libs.jakarta.servlet.api)
    compileOnly(libs.jspecify)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spring.security.web)
    runtimeOnly(libs.spring.security.oauth2.resource.server)

    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.servlet.api)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.security.web)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
