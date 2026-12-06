plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Performance test bundle for Spring " +
        "REST API applications with adapter, Jackson, and endpoint " +
        "benchmarks using JMH and Testcontainers."

dependencies {
    api(projects.adapterPerformanceTest)
    api(projects.jacksonPerformanceTest)
    api(projects.springReadablePerformanceTest)
    api(projects.springWritablePerformanceTest)
    api(projects.springActionPerformanceTest)
    api(libs.jmh.core)
    api(libs.jackson.databind)
    api(libs.testcontainers.postgresql)
    runtimeOnly(libs.postgresql)
}
