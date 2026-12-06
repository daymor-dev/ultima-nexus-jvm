plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Test - Vendor-neutral test contracts for input-port write-side operations."

dependencies {
    api(projects.applicationContractPatch)
    api(projects.applicationPortInputWritable)
    api(projects.domainIdentifiable)
    api(libs.junit.jupiter.api)
    implementation(projects.applicationException)
    implementation(libs.assertj.core)
    compileOnly(libs.jspecify)
}
