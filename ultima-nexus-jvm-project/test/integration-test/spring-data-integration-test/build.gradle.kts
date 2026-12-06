plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Base interfaces for Spring Data JPA" + " repository integration tests."

dependencies {
    api(projects.domainIdentifiable)
    api(libs.junit.jupiter.api)
    api(libs.spring.tx)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
}
