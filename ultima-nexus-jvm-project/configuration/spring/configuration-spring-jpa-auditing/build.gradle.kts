plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Enables Spring Data JPA auditing (@CreatedDate, @LastModifiedDate)."

dependencies {
    api(libs.jakarta.persistence.api)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.data.commons)
    api(libs.spring.data.jpa)
    runtimeOnly(projects.configurationSpringAuditing)
    runtimeOnly(libs.spring.aspects)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.hibernate)
    testImplementation(libs.spring.boot.jdbc)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.context)
    testRuntimeOnly(libs.h2)
    testRuntimeOnly(libs.logback.classic)
}
