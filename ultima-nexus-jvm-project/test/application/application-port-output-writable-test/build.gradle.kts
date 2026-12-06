plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Vendor-neutral test contracts for write-side output ports."

dependencies {
    api(projects.applicationPortOutputReadable)
    api(projects.applicationPortOutputWritable)
    api(projects.domainIdentifiable)
    api(libs.junit.jupiter.api)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
}
