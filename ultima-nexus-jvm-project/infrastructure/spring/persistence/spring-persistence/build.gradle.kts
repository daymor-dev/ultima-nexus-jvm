plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Persistence-behavior backends woven around the generated output port: a " +
        "retry behavior over Spring Framework's native RetryTemplate and a port-boundary metrics behavior over the " +
        "vendor-neutral MetricsRecorder. Each implements the neutral PersistenceBehavior SPI so a policy can wrap a " +
        "port with transient-failure retry and store-round-trip metrics without touching the use case."

dependencies {
    api(projects.applicationContractMetrics)
    api(projects.applicationContractPersistence)
    api(libs.spring.core)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}
