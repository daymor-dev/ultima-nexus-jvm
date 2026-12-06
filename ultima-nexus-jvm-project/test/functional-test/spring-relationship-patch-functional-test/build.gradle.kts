plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Test - Relationship wholesale-replace PATCH functional test interfaces (@Relationship(patchable) JSON Patch / Merge Patch on a collection)."

dependencies {
    api(projects.springFunctionalTest)
    api(libs.junit.jupiter.api)
    api(libs.spring.web)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
    runtimeOnly(libs.json.path)
}
