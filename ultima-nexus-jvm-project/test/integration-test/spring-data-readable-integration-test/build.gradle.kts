plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Read-side repository integration test" +
        " interfaces (findById, existsById, entity identity)."

dependencies {
    api(projects.domainIdentifiable)
    api(projects.springDataIntegrationTest)
    api(projects.springDataReadable)
    api(libs.junit.jupiter.api)
    api(libs.spring.tx)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.data.jpa)
}
