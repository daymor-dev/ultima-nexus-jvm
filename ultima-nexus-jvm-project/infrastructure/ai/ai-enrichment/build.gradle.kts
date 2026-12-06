plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Background AI enrichment engine: finds the rows an EnrichmentSource says " +
        "lack a value, queues them in bounded batches on the durable job queue within the AI quota, asks the " +
        "governed structured AI port, stores the valid answers and reports the rest, and is safe to run twice."

dependencies {
    api(projects.aiQuota)
    api(projects.applicationContractAi)
    api(projects.applicationContractEnrichment)
    api(projects.applicationContractJob)
    api(libs.reactor.core)
    implementation(projects.applicationContractTenancy)
    implementation(projects.applicationException)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
