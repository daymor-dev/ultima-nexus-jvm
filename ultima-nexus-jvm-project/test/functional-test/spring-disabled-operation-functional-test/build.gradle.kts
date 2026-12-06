plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Functional test interfaces asserting @GenerateStack-disabled operations return 405."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.spring.web)
    compileOnly(libs.jspecify)
}
