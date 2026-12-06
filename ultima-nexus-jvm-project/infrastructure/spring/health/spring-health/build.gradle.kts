plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Actuator health contributors for framework-specific backends Spring Boot does not cover, starting with the transactional event outbox (unprocessed-backlog readiness check)."

dependencies {
    api(libs.spring.boot.health)
    api(libs.spring.jdbc)
    compileOnly(libs.jackson.annotations)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testCompileOnly(libs.jackson.annotations)
}
