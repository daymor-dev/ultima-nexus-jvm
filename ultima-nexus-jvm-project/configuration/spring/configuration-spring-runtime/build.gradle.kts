plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Sets Spring application-runtime defaults (virtual threads, and HTTP/2 " +
        "when the server terminates TLS)."

dependencies {
    api(libs.spring.boot)
    api(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.spring.core)
}
