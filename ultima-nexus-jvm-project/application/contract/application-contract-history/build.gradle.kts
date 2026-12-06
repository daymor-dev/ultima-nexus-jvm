plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractEvent)
    api(projects.applicationContractPagination)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Audit-history contracts: the HistoryRecord one committed write appends, " +
        "the HistoryStrategy choosing full snapshots or field diffs, the HistoryQuery scoping a trail read, " +
        "and the HistoryPort / HistoryWriterPort seams every persistence backend implements as a peer."
