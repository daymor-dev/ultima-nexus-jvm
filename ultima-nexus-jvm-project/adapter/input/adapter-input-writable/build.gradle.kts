plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Adapter - Input adapter interfaces for write-side request handling."

dependencies {
    api(projects.adapter)
    api(projects.applicationContractPatch)
    api(projects.applicationContractReadable)
    api(projects.applicationPortInputWritable)
    api(projects.domainIdentifiable)
    implementation(projects.applicationException)

    testImplementation(projects.applicationPortOutputReadable)
    testImplementation(projects.applicationPortOutputWritable)
    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}
