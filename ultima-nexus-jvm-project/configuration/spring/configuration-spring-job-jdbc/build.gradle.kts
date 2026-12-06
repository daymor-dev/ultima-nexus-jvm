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
    api(projects.springJob)
    api(projects.springJobJdbc)
    api(libs.micrometer.observation)
    api(libs.spring.beans)
    api(libs.spring.boot.autoconfigure)
    api(libs.spring.boot.jdbc)
    api(libs.spring.context)
    api(libs.spring.core)
    api(libs.spring.jdbc)
    runtimeOnly(projects.configurationSpringJob)
    runtimeOnly(libs.spring.boot)

    testImplementation(projects.configurationSpringJob)
    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.spring.boot.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.logback.classic)
}

description =
    "Ultima Nexus JVM Configuration - Relational durable background-job wiring: when the application declares a " +
        "JobHandler and defines a data source, provisions the job table and publishes the JDBC store, the " +
        "JobQueuePort producers and clients call, and the JobWorker running every declared kind — the worker " +
        "switched off with ultima-nexus.job.worker.enabled=false on an instance that only enqueues."
