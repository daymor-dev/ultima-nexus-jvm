plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Local-filesystem file-storage backend: the LocalFileStorage that fulfils the " +
        "vendor-neutral FileStoragePort by streaming objects to and from a java.nio directory tree rooted at a " +
        "configured base path, one subdirectory per logical bucket, with no cloud dependency."

dependencies {
    api(projects.applicationContractFile)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
