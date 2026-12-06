plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractFilter)
    api(projects.applicationContractPatch)
    api(projects.domainIdentifiable)

    testImplementation(testFixtures(projects.domainIdentifiable))
    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Bulk contracts: BulkResult, BulkItemOutcome, BulkItemStatus, BulkItemError, BulkRequest, BulkLimits, BulkUpdatableFiltered, BulkPatchableFiltered, BulkDeletableFiltered (BulkOperation, BulkStrategy, BulkSafety live in annotation-jvm)."
