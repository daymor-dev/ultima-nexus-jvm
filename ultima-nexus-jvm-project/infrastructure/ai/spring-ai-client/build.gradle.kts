plugins {
    alias(libs.plugins.ultimanexus.jvm.bundle.spring.boot.simple.library)
    alias(libs.plugins.ultimanexus.jvm.feature.publish.java)
    alias(libs.plugins.ultimanexus.jvm.bundle.check)
    alias(libs.plugins.ultimanexus.jvm.bundle.test)
    alias(libs.plugins.ultimanexus.jvm.dependency.jspecify)
}

description =
    "Ultima Nexus JVM Infrastructure - Spring AI backend: the ChatClient-backed AiCompletionPort / AiStructuredPort, " +
        "the EmbeddingModel-backed EmbeddingPort, and the VectorStore-backed VectorStorePort that fulfil the " +
        "vendor-neutral AI contracts, translating each call and any failure back into the neutral contract."

dependencies {
    api(projects.applicationContractAi)
    api(libs.spring.ai.client.chat)
    api(libs.spring.ai.model)
    api(libs.spring.ai.vector.store)
    api(platform(libs.spring.ai.bom))
    implementation(libs.reactive.streams)
    implementation(libs.reactor.core)
    implementation(libs.spring.ai.commons)
    implementation(libs.spring.ai.vector.store.advisor)

    testImplementation(libs.assertj.core)
    testImplementation(libs.mockito.core)
    testImplementation(libs.mockito.junit.jupiter)
    testRuntimeOnly(libs.junit.jupiter.engine)
}
