plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Spring Batch file-staging bridge: the BatchFileResource that stages a " +
        "batch import upload through the vendor-neutral FileStoragePort into a local readable resource, and " +
        "exposes an upload-on-close writable resource so a batch export writes to a staged file that is stored " +
        "back through the port when the step completes. Keeps the batch job backend independent of the file " +
        "storage feature - only this optional bridge depends on both."

dependencies {
    api(projects.applicationContractFile)
    api(libs.spring.core)
    api(libs.spring.web)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
