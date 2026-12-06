plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.adapter)
    api(projects.applicationContractBulk)
    api(projects.applicationContractPatch)
    api(projects.applicationPortInputBulk)
    implementation(projects.domainIdentifiable)

    testImplementation(projects.annotationJvm)
    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}

description = "Ultima Nexus JVM Adapter - Input adapter interfaces for body-driven bulk write request handling."
