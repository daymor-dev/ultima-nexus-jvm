plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Patch - Jackson-backed BodyDeserializer adapter for the PATCH parser SPI."

dependencies {
    api(projects.springWebPatch)
    api(libs.jackson3.databind)
    implementation(libs.jackson3.core)

    testImplementation(libs.assertj.core)
}
