plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

dependencies {
    api(projects.applicationContractJob)
    api(projects.applicationContractTenancy)
    api(projects.r2dbcJob)
    api(projects.springJob)
    api(libs.micrometer.observation)
    api(libs.r2dbc.spi)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.r2dbc)
    implementation(projects.r2dbcStartup)
    runtimeOnly(projects.configurationSpringJob)
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.configurationSpringJob)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.reactive.streams)
    testImplementation(libs.reactor.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Configuration - Reactive durable background-job wiring: when the application declares a " +
        "ReactiveJobHandler and defines an R2DBC connection factory, provisions the job table and publishes the " +
        "R2DBC store, the ReactiveJobQueuePort producers and clients call, and the ReactiveJobWorker running every " +
        "declared kind on a bounded scheduler — the worker switched off with ultima-nexus.job.worker.enabled=false " +
        "on an instance that only enqueues."
