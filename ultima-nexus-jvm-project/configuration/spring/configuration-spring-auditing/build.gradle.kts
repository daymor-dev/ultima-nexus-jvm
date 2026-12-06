plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - The store-independent auditor: the Spring Security author of the audit " +
        "columns, blocking (AuditorAware) and reactive (ReactiveAuditorAware), for JPA, JDBC, jOOQ and R2DBC."

dependencies {
    api(libs.spring.boot)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.data.commons)
    implementation(libs.spring.context)
    compileOnly(libs.reactor.core)
    compileOnly(libs.spring.security.core)
    compileOnly(libs.spring.security.oauth2.jose)

    testImplementation(libs.assertj.core)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.security.core)
    testImplementation(libs.spring.security.oauth2.jose)
    testImplementation(libs.spring.security.oauth2.resource.server)
}
