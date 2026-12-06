plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.starter)
    alias(libs.plugins.ultimanexus.jvm.feature.spring.boot.library)
}

description =
    "Ultima Nexus JVM Starter - Observability family: aggregates the metrics (Prometheus), tracing " +
        "(OpenTelemetry bridge), and structured JSON-logging leaves so a consumer adopts the whole observability " +
        "capability — correlated metrics, traces, and logs — with one dependency."

dependencies {
    api(projects.starterSpringObservabilityMetrics)
    api(projects.starterSpringObservabilityTracing)
    api(projects.starterSpringObservabilityJsonLogging)
}
