plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Opt-in SecurityFilterChain with hardened defaults " +
        "(stateless JWT, HSTS, X-Frame-Options DENY, Content-Security-Policy, CSRF off)."

dependencies {
    api(projects.applicationContractSecurity)
    api(projects.configurationSpringWebPath)
    api(libs.spring.beans)
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.security.config)
    api(libs.spring.security.core)
    api(libs.spring.security.web)
    api(libs.spring.web)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)
    compileOnly(projects.springWebRateLimit)
    compileOnly(libs.jakarta.servlet.api)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spring.boot.actuator)
    compileOnly(libs.spring.boot.health)
    compileOnly(libs.spring.security.oauth2.client)
    compileOnly(libs.spring.security.oauth2.jose)
    compileOnly(libs.spring.security.oauth2.resource.server)

    testImplementation(projects.springWebRateLimit)
    testImplementation(libs.archunit)
    testImplementation(libs.assertj.core)
    testImplementation(libs.jakarta.servlet.api)
    testImplementation(libs.jspecify)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.boot.actuator)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.security.oauth2.client)
    testImplementation(libs.spring.security.oauth2.core)
    testImplementation(libs.spring.security.oauth2.jose)
    testImplementation(libs.spring.security.oauth2.resource.server)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.spring.boot.health)
    testRuntimeOnly(libs.spring.boot.starter.webflux)
    testRuntimeOnly(libs.spring.security.core)
    testRuntimeOnly(libs.spring.web)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude("org.springframework.security:spring-security-oauth2-resource-server")
        }
    }
}
