plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description = "Ultima Nexus JVM Auto-Configuration - Registers the Jackson-backed BodyDeserializer for the PATCH stack."

dependencies {
    api(projects.jacksonPatch)
    api(projects.springWebPatch)
    api(libs.jackson3.databind)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.jackson)
    api(libs.spring.context)
    compileOnly(libs.jackson3.datatype.hibernate7)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.logback.classic)
}
