plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
}

description =
    "Ultima Nexus JVM Starter - File attachments stored on the server's own filesystem. One dependency for the " +
        "whole @StoreFile surface: the neutral file contract the generated attachment endpoints are written " +
        "against, its Spring wiring, the local-filesystem backend that holds the bytes, and the 'files reconcile' " +
        "command with the command-line runtime that runs it. Point ultima-nexus.file.base-path at the directory to " +
        "store them under; moving to another backend later swaps this starter and nothing else."

dependencies {
    api(projects.applicationContractFile)
    api(projects.configurationSpringFile)
    runtimeOnly(projects.configurationSpringCli)
    runtimeOnly(projects.fileReconcile)
    runtimeOnly(projects.fileStorageLocal)
    runtimeOnly(projects.fileStorageLocalReactive)

    "functionalTestImplementation"(projects.springCliFunctionalTest)
    "functionalTestImplementation"(libs.assertj.core)
    "functionalTestImplementation"(libs.spring.boot)
    "functionalTestImplementation"(libs.spring.boot.autoconfigure)
    "functionalTestImplementation"(libs.spring.context)
    "functionalTestCompileOnly"(libs.jspecify)
    "functionalTestRuntimeOnly"(libs.h2)
    "functionalTestRuntimeOnly"(libs.spring.boot.jdbc)
    "functionalTestRuntimeOnly"(libs.spring.boot.starter.web)
}
