plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Write-side repository integration test" + " interfaces (save, deleteById)."

dependencies {
    api(projects.domainIdentifiable)
    api(projects.springDataIntegrationTest)
    api(projects.springDataWritable)
    api(libs.jakarta.persistence.api)
    api(libs.junit.jupiter.api)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
    runtimeOnly(libs.spring.boot)
    runtimeOnly(libs.spring.data.jpa)
}
