plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Read-side functional test interfaces (findById, existsById, business-key lookup)."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    implementation(libs.spring.web)
    compileOnly(libs.jspecify)
}
