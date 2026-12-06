plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Wires Spring Security implementations of the SecurityContextAccessor and FieldAuthorizer SPIs with runtime toggle."

dependencies {
    api(projects.applicationContractSecurity)
    api(projects.springSecurityReactive)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.web)
    implementation(projects.configurationSpringConfig)
    implementation(projects.springSecurity)
    implementation(libs.commons.logging)
    compileOnly(projects.applicationContractEvent)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spring.security.config)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.webflux)
    runtimeOnly(libs.spring.core)
    runtimeOnly(libs.spring.security.core)

    testImplementation(projects.applicationContractEvent)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.security.config)
    testImplementation(libs.spring.security.core)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.logback.classic)
    testRuntimeOnly(libs.spring.webflux)
}
