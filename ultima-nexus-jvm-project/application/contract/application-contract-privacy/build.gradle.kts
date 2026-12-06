plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.annotationJvm)
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Data-privacy contracts: the SubjectDataPort answering an access or erasure " +
        "request across a subject's whole reference graph, the SubjectExport it returns, the ErasureReport " +
        "distinguishing what was erased from what a LegalHoldPort lawfully withheld, and the SubjectKeyStorePort " +
        "whose key destruction makes a crypto-shred irreversible."
