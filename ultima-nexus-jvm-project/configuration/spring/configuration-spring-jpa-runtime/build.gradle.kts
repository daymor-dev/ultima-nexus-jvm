plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description = "Ultima Nexus JVM Auto-Configuration - Sets JPA persistence-runtime defaults (open-in-view=false)."

dependencies {
    api(libs.spring.boot)
    api(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.spring.core)
}
