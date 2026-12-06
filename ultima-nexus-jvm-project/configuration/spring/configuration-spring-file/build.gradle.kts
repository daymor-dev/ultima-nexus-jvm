plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.configuration.processor)
}

description =
    "Ultima Nexus JVM Auto-Configuration - Selects the file-storage backend from ultima-nexus.file.provider: the " +
        "default local-filesystem FileStoragePort rooted at a configured base path, or an S3-compatible object store " +
        "reached through an endpoint override. Each backend is conditional on its classes being present and on the " +
        "absence of an application-supplied port so a custom implementation can take over. Also registers the ffmpeg " +
        "image renderer behind @ImageRenditions attachments when its module is present, configured from " +
        "ultima-nexus.file.image.ffmpeg.*, and the ffmpeg audio renderer behind audio rendition derivations, " +
        "configured from ultima-nexus.file.audio.ffmpeg.*, and the per-kind tuning (concurrency, deadline, retry) of generated " +
        "background derivation jobs from ultima-nexus.file.derivation.jobs. Registers the files reconcile command when " +
        "file-reconcile is present, wired to the active storage backend's inventory and the application's JDBC or R2DBC client."

dependencies {
    api(projects.applicationContractFile)
    api(projects.fileDedupeJdbc)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(projects.fileStorageLocal)
    implementation(libs.slf4j.api)
    implementation(libs.spring.tx)
    compileOnly(projects.applicationContractJob)
    compileOnly(projects.applicationContractTenancy)
    compileOnly(projects.fileAudioFfmpeg)
    compileOnly(projects.fileImageFfmpeg)
    compileOnly(projects.fileReconcile)
    compileOnly(projects.fileStorageLocalReactive)
    compileOnly(projects.fileStorageS3)
    compileOnly(projects.fileStorageS3Reactive)
    compileOnly(libs.aws.sdk.auth)
    compileOnly(libs.aws.sdk.regions)
    compileOnly(libs.aws.sdk.s3)
    compileOnly(libs.picocli)
    compileOnly(libs.spring.jdbc)
    compileOnly(libs.spring.r2dbc)
    compileOnly(platform(libs.aws.sdk.bom))
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.applicationContractJob)
    testImplementation(projects.applicationContractTenancy)
    testImplementation(projects.fileAudioFfmpeg)
    testImplementation(projects.fileImageFfmpeg)
    testImplementation(projects.fileReconcile)
    testImplementation(projects.fileStorageLocalReactive)
    testImplementation(projects.fileStorageS3)
    testImplementation(projects.fileStorageS3Reactive)
    testImplementation(libs.assertj.core)
    testImplementation(libs.aws.sdk.s3)
    testImplementation(libs.r2dbc.h2)
    testImplementation(libs.r2dbc.spi)
    testImplementation(libs.spring.boot.test)
    testImplementation(libs.spring.jdbc)
    testImplementation(libs.spring.r2dbc)
    testImplementation(libs.spring.web)
    testImplementation(platform(libs.aws.sdk.bom))
    testRuntimeOnly(libs.aws.sdk.netty.nio.client)
    testRuntimeOnly(libs.h2)
    testRuntimeOnly(libs.jakarta.servlet.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.spring.webflux)
}

dependencyAnalysis {
    issues {
        onUnusedDependencies {
            exclude(":file-dedupe-jdbc")
        }
        onRuntimeOnly {
            exclude("org.springframework:spring-web")
        }
    }
}
