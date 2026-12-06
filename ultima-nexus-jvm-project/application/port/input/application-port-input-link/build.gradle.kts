plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractLink)
    api(projects.applicationPortOutputLink)
    api(projects.domainIdentifiable)

    testImplementation(libs.assertj.core)
}

description = "Ultima Nexus JVM Application - Input port interfaces for link-side use cases."
