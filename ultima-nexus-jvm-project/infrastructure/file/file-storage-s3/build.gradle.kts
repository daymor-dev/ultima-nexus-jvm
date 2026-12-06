plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - S3-compatible cloud file-storage backend: the S3FileStorage that fulfils the " +
        "vendor-neutral FileStoragePort by streaming objects through the AWS SDK v2 S3 client. With an endpoint " +
        "override and path-style access it speaks to any S3-compatible object store - AWS S3, Google Cloud Storage, " +
        "Oracle Cloud, MinIO, Backblaze B2 - selected entirely by configuration."

dependencies {
    api(projects.applicationContractFile)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.aws.sdk.auth)
    "integrationTestImplementation"(libs.aws.sdk.regions)
    "integrationTestImplementation"(libs.s3mock.testcontainers)
    "integrationTestRuntimeOnly"(libs.junit.jupiter.engine)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.aws.sdk.s3)
    api(platform(libs.aws.sdk.bom))
    implementation(libs.aws.sdk.core)
    runtimeOnly(libs.aws.sdk.apache.client)

    testImplementation(libs.assertj.core)
    testImplementation(libs.aws.sdk.aws.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
