plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.adapter)
    api(projects.applicationPortOutputBulk)
    implementation(projects.domainIdentifiable)

    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}

description = "Ultima Nexus JVM Adapter - Output adapter interfaces for body-driven bulk write response transformation."
