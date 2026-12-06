plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractBulk)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPagination)
    api(projects.applicationContractPatch)
    api(projects.applicationPortOutputFilter)
    api(projects.applicationPortOutputReadable)
    api(projects.domainIdentifiable)
    implementation(projects.applicationContractWritable)

    testImplementation(projects.annotationJvm)
    testImplementation(projects.applicationException)
    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Input port interfaces for filtered query use cases and predicate-driven bulk writes."
