plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.ultima.nexus.jvm.application)
    alias(libs.plugins.ultimanexus.jvm.bundle.generated.tests)
}

description =
    "Ultima Nexus JVM Reactive Background-Job Example - Focused WebFlux + R2DBC app showing the durable " +
        "background-job queue on the reactive stack: a ReactiveJobHandler rendering reports on a bounded " +
        "scheduler, enqueued idempotently, retried with backoff, given up, recovered after a lost worker, " +
        "replaced by a newer request, and listed per report for the client. A second handler writes through a generated owned " +
        "service as a declared system actor."

extra["featuresCovered"] =
    listOf(
        "GenerateStack",
        "GenerateDto",
        "GenerateTests",
        "PersistR2dbc",
        "ExposeReactiveRest",
        "ReactiveJobHandler",
        "OwnedBy",
    )

dependencies {
    implementation("dev.daymor.ultimanexus.jvm:application-contract-job:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:application-contract-security:${project.version}")
    implementation("dev.daymor.ultimanexus.jvm:reactor-flow:${project.version}")
    implementation(libs.reactor.core)
    runtimeOnly("dev.daymor.ultimanexus.jvm:starter-spring-migrations-flyway:${project.version}")
    runtimeOnly(libs.postgresql)
    runtimeOnly(libs.r2dbc.postgresql)

    functionalTestImplementation(libs.assertj.core)
    functionalTestImplementation(libs.awaitility)
    functionalTestImplementation(libs.spring.r2dbc)
    functionalTestRuntimeOnly(libs.testcontainers.postgresql)
    functionalTestRuntimeOnly(libs.testcontainers.r2dbc)
}
