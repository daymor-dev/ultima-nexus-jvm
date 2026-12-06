plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description = "Ultima Nexus JVM Application - Input port interfaces for projected query use cases."

dependencies {
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractProjection)
    api(projects.applicationContractSecurity)
    api(projects.applicationPortOutputProjection)
    implementation(projects.applicationException)
    implementation(projects.domainIdentifiable)

    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}
