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
    api(libs.micrometer.observation)
    api(libs.spring.context)
    api(libs.spring.core)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testImplementation(libs.micrometer.observation.test)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testImplementation(libs.spring.test)
    testRuntimeOnly(libs.junit.jupiter.engine)
}

description =
    "Ultima Nexus JVM Infrastructure - Durable background jobs, blocking runtime: the JobWorker claiming each " +
        "declared kind's due jobs up to its concurrency and running them on virtual threads under a per-attempt " +
        "deadline, recording success, a backoff retry or a give-up through one compare-and-set per transition and " +
        "handing back what a stopped worker leaves behind; the DefaultJobQueue producers and clients call; one " +
        "Micrometer observation per attempt; and the schema script and statements every relational or reactive " +
        "store shares."
