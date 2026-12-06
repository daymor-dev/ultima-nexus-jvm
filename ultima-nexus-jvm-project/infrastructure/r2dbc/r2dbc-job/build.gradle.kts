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
    api(projects.r2dbcStartup)
    api(projects.springJob)
    "integrationTestImplementation"(libs.assertj.core)
    "integrationTestImplementation"(libs.reactive.streams)
    "integrationTestImplementation"(libs.testcontainers.postgresql)
    "integrationTestRuntimeOnly"(libs.r2dbc.postgresql)
    "integrationTestRuntimeOnly"(libs.testcontainers)
    api(libs.micrometer.observation)
    api(libs.r2dbc.spi)
    api(libs.reactor.core)
    api(libs.spring.beans)
    api(libs.spring.context)
    api(libs.spring.r2dbc)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)
    compileOnly(libs.micrometer.context.propagation)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.reactor.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Reactive durable background-job store and worker: the R2dbcJobStore " +
        "running the shared claim, lease, compare-and-set, retry, give-up, recovery and supersession statements " +
        "over DatabaseClient without blocking, the ReactiveJobWorker subscribing each claimed attempt on a bounded " +
        "job scheduler under its deadline so no event loop ever blocks, the DefaultReactiveJobQueue producers and " +
        "clients call, and the initializer provisioning the table over the reactive connection factory."
