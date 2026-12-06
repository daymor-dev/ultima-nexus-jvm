plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies { testImplementation(libs.assertj.core) }

description =
    "Ultima Nexus JVM Application - Metrics contracts: MetricsRecorder (vendor-neutral counter/timer port) + OperationMetricNames for per-operation business metrics."
