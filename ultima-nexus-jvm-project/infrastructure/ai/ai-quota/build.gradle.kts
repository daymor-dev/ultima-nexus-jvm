plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.bundle.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Outbound AI quota governor: an ordered model chain with per-model " +
        "requests/tokens per minute and per day, persisted per-day counters behind the AiUsageLedger port, " +
        "provider-timezone reset, 429 blocks and request spacing, embeddings pinned to one model, and governed " +
        "wrappers that implement the AI ports so an application keeps injecting the same ports."

dependencies {
    api(projects.applicationContractAi)
    api(projects.applicationContractJob)
    api(libs.reactor.core)
    implementation(projects.reactorFlow)
    implementation(libs.reactive.streams)
    implementation(libs.slf4j.api)
    compileOnly(libs.spotbugs.annotations)

    testImplementation(libs.assertj.core)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
