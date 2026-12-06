plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Application - Transport-neutral input ports for business-action use cases."

dependencies {
    api(projects.applicationContractAction)
    api(projects.applicationContractBulk)
    api(projects.applicationContractFilter)
    api(projects.applicationPortOutputFilter)
    api(projects.applicationPortOutputReadable)
    api(projects.applicationPortOutputWritable)
    api(projects.domainIdentifiable)
    implementation(projects.applicationContractPagination)
    implementation(projects.applicationException)

    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}
