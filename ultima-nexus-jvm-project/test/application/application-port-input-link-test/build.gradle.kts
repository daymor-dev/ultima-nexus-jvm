plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Vendor-neutral test contracts for input link ports."

dependencies {
    api(projects.applicationPortInputLink)
    api(projects.domainIdentifiable)
    api(libs.junit.jupiter.api)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
}
