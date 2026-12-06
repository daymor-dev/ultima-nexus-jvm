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
    "Ultima Nexus JVM Application - File-storage contracts: the FileStoragePort store/retrieve/delete seam and the " +
        "vendor-neutral FileStorageRequest / FileRef / FileContent / FileStorageException carriers that decouple the " +
        "generated multipart endpoints from any concrete object store (local filesystem, S3-compatible cloud, ...), " +
        "and the ImageRenditionPort / ImageRenditionSpec seam an image renderer implements."
