plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractPagination)
    api(projects.applicationContractSecurity)
    api(projects.applicationPortOutputPagination)
    implementation(projects.domainIdentifiable)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Output port contract for streaming tabular exports (columns, rows, masking, paged row walking)."
