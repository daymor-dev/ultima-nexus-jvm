plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractHistory)
    api(projects.springHistoryJpa)
    api(libs.jackson3.databind)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.jdbc)
    api(libs.spring.context)
    api(libs.spring.jdbc)
    implementation(projects.applicationContractPagination)
    implementation(projects.springHistory)
    runtimeOnly(libs.spring.boot)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.beans)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Relational audit-history store: registers the JDBC-backed store fulfilling " +
        "both history ports, the initializer provisioning the shared trail table, and the codec binding the recorded " +
        "state to the application's own serializer."
