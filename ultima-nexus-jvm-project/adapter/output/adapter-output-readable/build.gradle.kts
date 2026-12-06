plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Adapter - Output adapter interfaces for read-side response transformation."

dependencies {
    api(projects.adapter)
    api(projects.applicationPortOutputReadable)
    implementation(projects.domainIdentifiable)

    testImplementation(libs.assertj.core)
}
