plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive local-filesystem file-storage backend: the ReactiveLocalFileStorage " +
        "that fulfils the vendor-neutral ReactiveFileStoragePort by streaming byte chunks to and from a java.nio " +
        "directory tree through non-blocking AsynchronousFileChannel I/O, so a WebFlux upload or download never " +
        "blocks the event loop. The reactive twin of the blocking LocalFileStorage, with no cloud dependency."

dependencies {
    api(projects.applicationContractFile)
    api(projects.fileStorageLocal)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    implementation(libs.spring.core)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
