plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.java.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractMetrics)

    testImplementation(libs.assertj.core)
}

description =
    "Ultima Nexus JVM Application - Saga contracts: the SagaCoordinatorPort / " +
        "ReactiveSagaCoordinatorPort orchestration seam, the SagaStep action/compensation pair with " +
        "pivot semantics, and the SagaLogPort durable record that lets an interrupted saga resume."
