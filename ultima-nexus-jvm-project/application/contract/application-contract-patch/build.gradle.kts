plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.annotationJvm)
    api(projects.applicationContractReadable)
    api(projects.domainIdentifiable)
    implementation(projects.applicationException)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Patch contracts: Patch sealed interface, MergeDtoPatch, MergePatch, JsonPatch, JsonPatchOperation, PatchApplier SPI, ScalarAssignment, AssignmentKind."
