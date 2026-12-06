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
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractPatch)
    api(projects.applicationPortOutputFilter)
    api(projects.domainIdentifiable)

    testImplementation(projects.annotationJvm)
    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Adapter - Output adapter interfaces for filtered read-side queries and predicate-driven bulk writes."
