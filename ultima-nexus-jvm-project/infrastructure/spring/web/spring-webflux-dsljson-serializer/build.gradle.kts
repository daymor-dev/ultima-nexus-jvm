plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.report)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Spring WebFlux - DSL-JSON Encoder/Decoder integration for reflection-free, " +
        "high-performance non-blocking JSON I/O."

dependencies {
    api(projects.dsljsonSerializer)
    api(libs.reactive.streams)
    api(libs.reactor.core)
    api(libs.spring.core)
    implementation(projects.adapterSerializer)
    implementation(libs.spring.web)
    runtimeOnly(libs.dsl.json)

    allTestRuntimeOnly(libs.spring.core)

    testImplementation(libs.assertj.core)
    testImplementation(libs.netty.buffer)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
