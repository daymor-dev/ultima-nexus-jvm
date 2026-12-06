plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Spring Security implementations of the SecurityContextAccessor and FieldAuthorizer SPIs."

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractSecurity)
    implementation(libs.slf4j.api)
    implementation(libs.spring.core)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.security.oauth2.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.security.core)
    testImplementation(libs.spring.security.oauth2.jose)
    testRuntimeOnly(libs.logback.classic)
}
