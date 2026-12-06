plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive S3-compatible cloud file-storage backend: the ReactiveS3FileStorage " +
        "that fulfils the vendor-neutral ReactiveFileStoragePort through the AWS SDK v2 async S3 client, streaming " +
        "byte chunks up via AsyncRequestBody.fromPublisher and down via AsyncResponseTransformer.toPublisher so a " +
        "WebFlux transfer never blocks the event loop. The reactive twin of the blocking S3FileStorage, speaking to " +
        "any S3-compatible store selected entirely by configuration."

dependencies {
    api(projects.applicationContractFile)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.aws.sdk.auth)
    "integrationTestImplementation"(libs.aws.sdk.aws.core)
    "integrationTestImplementation"(libs.aws.sdk.regions)
    "integrationTestImplementation"(libs.reactor.core)
    "integrationTestImplementation"(libs.s3mock.testcontainers)
    "integrationTestRuntimeOnly"(libs.junit.jupiter.engine)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.aws.sdk.s3)
    api(platform(libs.aws.sdk.bom))
    implementation(projects.reactorFlow)
    implementation(libs.aws.sdk.core)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    runtimeOnly(libs.aws.sdk.netty.nio.client)
}
