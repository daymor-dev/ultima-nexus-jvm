plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
}

description =
    "Ultima Nexus JVM Starter - File attachments stored in an S3-compatible object store. One dependency for the " +
        "whole @StoreFile surface: the neutral file contract the generated attachment endpoints are written " +
        "against, its Spring wiring, the S3 backend that holds the bytes, and the 'files reconcile' command with the " +
        "command-line runtime that runs it."

dependencies {
    api(projects.applicationContractFile)
    api(projects.configurationSpringFile)
    runtimeOnly(projects.configurationSpringCli)
    runtimeOnly(projects.fileReconcile)
    runtimeOnly(projects.fileStorageS3)
    runtimeOnly(projects.fileStorageS3Reactive)

    "functionalTestImplementation"(projects.springCliFunctionalTest)
    "functionalTestImplementation"(libs.assertj.core)
    "functionalTestImplementation"(libs.spring.boot)
    "functionalTestImplementation"(libs.spring.boot.autoconfigure)
    "functionalTestCompileOnly"(libs.jspecify)
    "functionalTestRuntimeOnly"(libs.h2)
    "functionalTestRuntimeOnly"(libs.spring.boot.jdbc)
    "functionalTestRuntimeOnly"(libs.spring.boot.starter.web)
}
