plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Read-side service integration test" + " interfaces (findById)."

dependencies {
    api(projects.springServiceIntegrationTest)
    api(projects.springServiceReadable)
    api(libs.junit.jupiter.api)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.data.jpa)
}
